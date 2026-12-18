"""Create an independent UV unwrap and editable texture set for ARKON.

The accepted GLB is read-only. xatlas splits vertices at UV seams only.
The output albedo and emission are transferred from explicitly hand-drawn
projection maps. The previous color atlas is not used for paint selection.
"""
import argparse
import io
import json
import struct
from pathlib import Path

import numpy as np
import xatlas
from PIL import Image, ImageDraw
from scipy import ndimage
from arkon_manual_paint import paint_maps, S, DARK


def load_glb(path):
    data = Path(path).read_bytes()
    magic, version, size = struct.unpack_from("<4sII", data)
    if (magic, version, size) != (b"glTF", 2, len(data)):
        raise ValueError("Invalid GLB")
    n, tag = struct.unpack_from("<I4s", data, 12)
    assert tag == b"JSON"
    doc = json.loads(data[20:20+n])
    m, tag = struct.unpack_from("<I4s", data, 20+n)
    assert tag == b"BIN\x00"
    binary = memoryview(data)[28+n:28+n+m]
    prim = doc["meshes"][0]["primitives"][0]

    def read(index, width):
        a = doc["accessors"][index]
        v = doc["bufferViews"][a["bufferView"]]
        dtype = np.dtype({5121:"u1",5123:"<u2",5125:"<u4",5126:"<f4"}[a["componentType"]])
        offset = v.get("byteOffset",0)+a.get("byteOffset",0)
        stride = v.get("byteStride",width*dtype.itemsize)
        return np.ndarray((a["count"],width),dtype=dtype,buffer=binary,offset=offset,
                          strides=(stride,dtype.itemsize)).copy()

    def texture(info):
        if info is None:
            return None
        im = doc["images"][doc["textures"][info["index"]]["source"]]
        v = doc["bufferViews"][im["bufferView"]]
        start = v.get("byteOffset",0)
        return np.array(Image.open(io.BytesIO(binary[start:start+v["byteLength"]])).convert("RGB"))

    attrs = prim["attributes"]
    mat = doc["materials"][prim.get("material",0)]
    return (read(attrs["POSITION"],3),read(attrs["NORMAL"],3),
            read(attrs["TEXCOORD_0"],2),read(prim["indices"],1).reshape(-1,3),
            texture(mat.get("pbrMetallicRoughness",{}).get("baseColorTexture")),
            texture(mat.get("emissiveTexture")),mat)


def seal_small_bay_gaps(pos,norm,uv,faces,base):
    """Seal only verified small closed boundary loops in the side-bay rim.
    Do not fill the hangar mouth, modify existing triangles or move vertices."""
    unique,first,welded=np.unique(np.round(pos,7),axis=0,return_index=True,return_inverse=True)
    welded=welded.reshape(-1)
    tri=welded[faces]
    directed=np.concatenate([tri[:,[0,1]],tri[:,[1,2]],tri[:,[2,0]]])
    keys=np.sort(directed,axis=1)
    _,inverse,counts=np.unique(keys,axis=0,return_inverse=True,return_counts=True)
    boundary=directed[counts[inverse.reshape(-1)]==1]
    nexts={};prevs={}
    for a,b in boundary:
        a=int(a);b=int(b)
        nexts.setdefault(a,[]).append(b);prevs.setdefault(b,[]).append(a)
    lo=pos.min(0);hi=pos.max(0);span=hi-lo
    axis=2 if span[2]>=span[0] else 0
    cross=0 if axis==2 else 2
    length=float(span[axis]);center=(lo+hi)*.5
    def width(high):
        selected=pos[pos[:,axis]>hi[axis]-.15*length] if high else pos[pos[:,axis]<lo[axis]+.15*length]
        return np.ptp(selected[:,cross]) if len(selected) else np.inf
    sign=1 if width(True)<=width(False) else -1
    # Prior build measured both bay bounds around x=516..624,
    # y=223..288 in the side projection of length 1000.
    neutral=base.astype(np.int16)
    good=(neutral.max(2)-neutral.min(2)<15)&(neutral.mean(2)>35)&(neutral.mean(2)<75)
    pts=np.argwhere(good)
    if not len(pts):
        print("Bay gap repair skipped: no neutral material sample",flush=True)
        return pos,norm,uv,faces
    ty,tx=pts[len(pts)//2]
    neutral_uv=np.array([(tx+.5)/base.shape[1],(ty+.5)/base.shape[0]],np.float32)
    visited=set();added_p=[];added_n=[];added_uv=[];added_faces=[]
    for start in nexts:
        if start in visited:continue
        loop=[];cur=start
        while cur not in visited and len(nexts.get(cur,[]))==1 and len(prevs.get(cur,[]))==1:
            visited.add(cur);loop.append(cur);cur=nexts[cur][0]
        if cur!=start or not 3<=len(loop)<=96:continue
        pts3=pos[first[np.array(loop)]]
        q=(pts3-center)/length
        zx=q[:,axis]*sign+.5
        yy=.21-q[:,1]
        side=np.abs(q[:,cross])
        # Restrict to the upper/bottom frame edges and small openings.
        if not (zx.min()>.505 and zx.max()<.645 and side.min()>.045):continue
        if not ((yy.min()>.210 and yy.max()<.250) or (yy.min()>.262 and yy.max()<.307)):continue
        if np.ptp(zx)>.032 or np.ptp(yy)>.024 or np.max(np.ptp(q,axis=0))>.038:continue
        mean=pts3.mean(0)
        _,sv,basis=np.linalg.svd(pts3-mean,full_matrices=False)
        if sv[1]<1e-10 or sv[2]>sv[1]*.18:continue
        flat=(pts3-mean)@basis[:2].T
        edges=np.roll(flat,-1,axis=0)-flat
        following=np.roll(edges,-1,axis=0)
        turns=edges[:,0]*following[:,1]-edges[:,1]*following[:,0]
        # Fan cap only convex simple rims; do not guess at complex damage.
        tol=max(float(np.abs(turns).max())*1e-4,1e-12)
        if np.any(turns>tol) and np.any(turns<-tol):continue
        rev=pts3[::-1]
        normal=np.cross(rev-mean,np.roll(rev,-1,axis=0)-mean).sum(0)
        mag=np.linalg.norm(normal)
        if mag<1e-12:continue
        normal=normal/mag
        offset=len(pos)+len(added_p)
        added_p.extend([*rev,mean])
        added_n.extend([normal]*(len(loop)+1))
        added_uv.extend([neutral_uv]*(len(loop)+1))
        for j in range(len(loop)):
            added_faces.append([offset+j,offset+(j+1)%len(loop),offset+len(loop)])
    print("Verified small bay boundary caps:",len(added_p)-len(added_faces),
          "added triangles:",len(added_faces),flush=True)
    if not added_faces:return pos,norm,uv,faces
    return (np.concatenate([pos,np.asarray(added_p,np.float32)]),
            np.concatenate([norm,np.asarray(added_n,np.float32)]),
            np.concatenate([uv,np.asarray(added_uv,np.float32)]),
            np.concatenate([faces,np.asarray(added_faces,faces.dtype)]))


def unwrap(pos,faces):
    atlas=xatlas.Atlas()
    atlas.add_mesh(np.ascontiguousarray(pos,np.float32),np.ascontiguousarray(faces,np.uint32))
    pack=xatlas.PackOptions()
    pack.resolution=4096
    pack.padding=4
    pack.texels_per_unit=0.0
    pack.bilinear=True
    pack.create_image=True
    atlas.generate(pack_options=pack)
    mapping, new_faces, uv=atlas[0]
    mapping=np.asarray(mapping,dtype=np.int64)
    new_faces=np.asarray(new_faces,dtype=np.int64).reshape(-1,3)
    uv=np.asarray(uv,np.float32)
    assert len(new_faces)==len(faces), "Triangle count changed"
    assert np.isfinite(uv).all() and uv.min()>=-1e-5 and uv.max()<=1.00001
    assert atlas.atlas_count==1, "Multiple atlases: adjust packing before integrating"
    # A UV cut may duplicate vertices, but may never modify the triangles.
    original=faces.astype(np.int64)
    mapped=mapping[new_faces]
    if not np.array_equal(mapped,original):
        def canonical(a):
            # Allow cyclic permutations, not reversed face winding.
            k=np.argmin(a,axis=1)
            return np.take_along_axis(a,(k[:,None]+np.arange(3))%3,axis=1)
        a=canonical(mapped); b=canonical(original)
        assert np.array_equal(a[np.lexsort(a.T[::-1])],b[np.lexsort(b.T[::-1])]), "Hull triangles changed"
    print("UV charts:",atlas.get_mesh_chart_count(0),"packed size:",atlas.width,atlas.height,
          "utilization:",atlas.utilization,"vertices:",len(mapping),"faces:",len(new_faces),flush=True)
    return atlas,mapping,new_faces,uv


def samples(tri,w,h):
    lo=np.maximum(np.floor(tri.min(axis=0)).astype(int),0)
    hi=np.minimum(np.ceil(tri.max(axis=0)).astype(int),[w-1,h-1])
    if np.any(hi<lo):return None
    a,b,c=tri
    u=b-a;v=c-a
    det=u[0]*v[1]-u[1]*v[0]
    if abs(det)<1e-10:return None
    yy,xx=np.mgrid[lo[1]:hi[1]+1,lo[0]:hi[0]+1]
    dx=xx+.5-a[0];dy=yy+.5-a[1]
    s=(dx*v[1]-dy*v[0])/det;t=(u[0]*dy-u[1]*dx)/det
    mask=(s>=-1e-5)&(t>=-1e-5)&(s+t<=1.00001)
    if not mask.any():return None
    return yy[mask],xx[mask],np.stack([1-s[mask]-t[mask],s[mask],t[mask]],axis=1)


def bake(new_uv,faces,pos,norm,size,maps):
    """Only rasterize the explicitly drawn projection maps into UV charts.
    No legacy colors, feature masks, brightness or panel classification."""
    w=h=size
    color=np.zeros((h,w,3),np.uint8)
    glow=np.zeros_like(color)
    occupied=np.zeros((h,w),bool)
    px=new_uv*np.array([w,h])
    lo=pos.min(0);hi=pos.max(0);span=hi-lo
    axis=2 if span[2]>=span[0] else 0
    cross=0 if axis==2 else 2
    length=max(float(span[axis]),1e-6)
    centered=(pos-(hi+lo)*.5)/length
    def end_width(high):
        selected=pos[pos[:,axis]>hi[axis]-.15*length] if high else pos[pos[:,axis]<lo[axis]+.15*length]
        return np.ptp(selected[:,cross]) if len(selected) else np.inf
    sign=1 if end_width(True)<=end_width(False) else -1
    lateral_sign=sign if axis==2 else -sign
    half_beam=max(float(span[cross])/(2*length),1e-6)
    top,left,right=[tuple(np.asarray(im) for im in pair) for pair in maps]
    def sample(arr,x,y):
        xx=np.clip(np.floor(x*S).astype(np.int32),0,arr.shape[1]-1)
        yy=np.clip(np.floor(y*S).astype(np.int32),0,arr.shape[0]-1)
        return arr[yy,xx]
    for fi,ids in enumerate(faces):
        out=samples(px[ids],w,h)
        if out is None:continue
        yy,xx,bc=out
        p=bc@centered[ids]
        normal=norm[ids].mean(axis=0)
        normal/=max(float(np.linalg.norm(normal)),1e-8)
        x=p[:,cross]*lateral_sign
        z=p[:,axis]*sign
        sx=(z+.5)*1000
        sy=(.21-p[:,1])*1000
        tx=50+(z+.5)*402
        ty=206+x/half_beam*68
        rgb=np.tile(np.array(DARK,dtype=np.uint8),(len(xx),1))
        em=np.zeros_like(rgb)
        # Projection routing is geometric only; every color comes from
        # the hand-authored top/side maps, including lamp placement.
        if normal[1]>.48:
            rgb=sample(top[0],tx,ty)
            em=sample(top[1],tx,ty)
        outward=np.abs(x)>.034
        side_facing=abs(normal[cross])>.32
        bay=(sx>516)&(sx<624)&(sy>222)&(sy<288)
        # The marked bay contains slanted and downward-facing inner
        # surfaces, so transfer its hand-painted interior there as well.
        side_area=outward&((side_facing and normal[1]<.75)|(bay&(normal[1]<.45)))
        for selection,paint in ((side_area&(x<0),left),(side_area&(x>=0),right)):
            if selection.any():
                rgb[selection]=sample(paint[0],sx[selection],sy[selection])
                em[selection]=sample(paint[1],sx[selection],sy[selection])
        color[yy,xx]=rgb
        glow[yy,xx]=em
        occupied[yy,xx]=True
        if fi%100000==0:print("Manual map transferred triangles:",fi,flush=True)
    assert occupied.any()
    print("Manual paint raster coverage:",float(occupied.mean()),flush=True)
    dist,nearest=ndimage.distance_transform_edt(~occupied,return_indices=True)
    pad=(dist<=4)&(~occupied)
    for arr in (color,glow):
        arr[pad]=arr[nearest[0][pad],nearest[1][pad]]
    return color,glow,occupied


def glb(path,pos,norm,uv,faces,base,glow):
    blob=bytearray();views=[];accessors=[]
    def view(raw,target=None):
        while len(blob)%4:blob.append(0)
        item={"buffer":0,"byteOffset":len(blob),"byteLength":len(raw)}
        if target:item["target"]=target
        blob.extend(raw);views.append(item);return len(views)-1
    def acc(values,dtype,kind,target,component):
        a=np.asarray(values,dtype=dtype)
        i=view(a.tobytes(),target)
        item={"bufferView":i,"byteOffset":0,"componentType":component,
              "count":len(a),"type":kind}
        if kind=="VEC3" and target==34962:
            item.update(min=a.min(0).tolist(),max=a.max(0).tolist())
        accessors.append(item);return len(accessors)-1
    p=acc(pos,"<f4","VEC3",34962,5126)
    n=acc(norm,"<f4","VEC3",34962,5126)
    t=acc(uv,"<f4","VEC2",34962,5126)
    i=acc(faces.reshape(-1),"<u4","SCALAR",34963,5125)
    def png(arr):
        out=io.BytesIO();Image.fromarray(arr,"RGB").save(out,format="PNG");return out.getvalue()
    images=[{"bufferView":view(png(a)),"mimeType":"image/png"} for a in (base,glow)]
    while len(blob)%4:blob.append(0)
    doc={"asset":{"version":"2.0","generator":"ASTRAQUOR custom UV"},
         "scene":0,"scenes":[{"nodes":[0]}],"nodes":[{"mesh":0}],
         "meshes":[{"primitives":[{"attributes":{"POSITION":p,"NORMAL":n,"TEXCOORD_0":t},
                                     "indices":i,"material":0}]}],
         "materials":[{"name":"ARKON_CUSTOM_UV","pbrMetallicRoughness":{
             "baseColorTexture":{"index":0},"metallicFactor":0.65,"roughnessFactor":0.5},
             "emissiveTexture":{"index":1},"emissiveFactor":[1,1,1]}],
         "textures":[{"source":0},{"source":1}],"images":images,
         "bufferViews":views,"accessors":accessors,"buffers":[{"byteLength":len(blob)}]}
    head=json.dumps(doc,separators=(",",":")).encode();head+=b" "*((-len(head))%4)
    Path(path).write_bytes(struct.pack("<4sII",b"glTF",2,28+len(head)+len(blob))+
                           struct.pack("<I4s",len(head),b"JSON")+head+
                           struct.pack("<I4s",len(blob),b"BIN\x00")+blob)


def main():
    parser=argparse.ArgumentParser()
    parser.add_argument("source");parser.add_argument("output")
    args=parser.parse_args()
    out=Path(args.output);out.mkdir(parents=True,exist_ok=True)
    pos,norm,old_uv,faces,base,emission,_=load_glb(args.source)
    pos,norm,old_uv,faces=seal_small_bay_gaps(pos,norm,old_uv,faces,base)
    atlas,mapping,new_faces,uv=unwrap(pos,faces)
    # Keep a square mobile-friendly 4K map, including chart padding.
    maps=paint_maps()
    for name,pair in zip(("top","left","right"),maps):
        pair[0].save(out/("manual_"+name+"_albedo.png"))
        pair[1].save(out/("manual_"+name+"_emission.png"))
    color,glow,occupied=bake(uv,new_faces,pos[mapping],norm[mapping],4096,maps)
    Image.fromarray(color,"RGB").save(out/"basecolor_custom.png")
    Image.fromarray(glow,"RGB").save(out/"emissive_custom.png")
    Image.fromarray(occupied.astype(np.uint8)*255,"L").save(out/"uv_coverage.png")
    if atlas.chart_image is not None:
        Image.fromarray(np.asarray(atlas.chart_image)).save(out/"uv_charts.png")
    # Editable mesh with independent UVs and newly painted materials.
    glb(out/"ARKON-M7-custom-UV.glb",pos[mapping],norm[mapping],uv,new_faces,color,glow)
    # Store the new coordinates and source mapping for repeatable painting.
    np.savez_compressed(out/"uv_mapping.npz",vertex_mapping=mapping,faces=new_faces,uv=uv)
    print("Custom UV assets complete. Original triangles and positions retained; only verified small rim caps may be added.",flush=True)

if __name__=="__main__":
    main()
