"""Create an independent UV unwrap and editable texture set for ARKON.

The accepted GLB is read-only. xatlas splits vertices at UV seams only.
The original color/emission is used solely as a feature-location reference.
The output albedo is generated anew from geometry and selected material masks.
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
from scipy.sparse import coo_matrix
from scipy.sparse.csgraph import connected_components
from arkon_surface import paint_markings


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


def panel_classes(pos,faces,old_uv,base):
    """Assign complete connected near-coplanar surface regions, not a
    longitudinal stripe. Weld positions only for adjacency, never output."""
    _, welded=np.unique(np.round(pos,7),axis=0,return_inverse=True)
    tri=pos[faces]
    cross=np.cross(tri[:,1]-tri[:,0],tri[:,2]-tri[:,0])
    area=np.linalg.norm(cross,axis=1)
    normals=cross/np.maximum(area[:,None],1e-12)
    f=welded[faces]
    edges=np.sort(np.concatenate([f[:,[0,1]],f[:,[1,2]],f[:,[2,0]]]),axis=1)
    owner=np.tile(np.arange(len(faces)),3)
    order=np.lexsort((edges[:,1],edges[:,0]))
    edges=edges[order];owner=owner[order]
    shared=np.all(edges[1:]==edges[:-1],axis=1)
    a=owner[:-1][shared];b=owner[1:][shared]
    good=(np.sum(normals[a]*normals[b],axis=1)>.965)&(a!=b)
    a=a[good];b=b[good]
    graph=coo_matrix((np.ones(len(a),np.uint8),(a,b)),shape=(len(faces),len(faces))).tocsr()
    count,group=connected_components(graph,directed=False)
    weights=np.maximum(area,1e-12)
    den=np.bincount(group,weights=weights,minlength=count)
    def mean(x):return np.bincount(group,weights=x*weights,minlength=count)/den
    uv=old_uv[faces].mean(1)
    h,w=base.shape[:2]
    rgb=base[np.clip((uv[:,1]*h).astype(int),0,h-1),np.clip((uv[:,0]*w).astype(int),0,w-1)].astype(np.float32)
    lum=rgb.mean(1);sat=rgb.max(1)-rgb.min(1)
    center=tri.mean(1)
    sy=max(float(np.ptp(pos[:,1])),1e-6)
    relative_y=(center[:,1]-pos[:,1].min())/sy
    up=mean(normals[:,1])
    height=mean(relative_y)
    brightness=mean(lum)
    neutral=mean(sat)<63
    # Light face material on broad upward armor and light vertical plates;
    # dark on actual steep seams, undersides and mechanical recesses.
    light=((up>.52)&(height>.31)&((brightness>45)|(den>np.percentile(den,85))))|((np.abs(up)<.42)&(brightness>108)&neutral&(height>.34))
    seam=(brightness<32)&(np.abs(up)<.63)
    result=np.where(seam[group],0,np.where(light[group],2,1)).astype(np.uint8)
    print("Connected material regions:",count,"light faces:",int((result==2).sum()),"seam faces:",int((result==0).sum()),flush=True)
    return result


def bake(old_uv,new_uv,faces,base,emission,pos,norm,size):
    """Paint all chart texels with a new material palette. Old RGB samples
    serve only to locate blue lamps, warm grille metal and amber openings."""
    assert base is not None
    w=h=size
    color=np.zeros((h,w,3),np.uint8)
    glow=np.zeros_like(color)
    reference=np.zeros_like(color)
    occupied=np.zeros((h,w),bool)
    px=new_uv*np.array([w,h])
    lo=pos.min(0);hi=pos.max(0)
    span=hi-lo
    long_axis=2 if span[2]>=span[0] else 0
    cross_axis=0 if long_axis==2 else 2
    scale=max(span[long_axis],1e-6)
    centered=(pos-(hi+lo)*.5)/scale
    # Determine the bow consistently with the importer and side stencil.
    def end_width(high):
        q=pos[pos[:,long_axis]>hi[long_axis]-.15*scale] if high else pos[pos[:,long_axis]<lo[long_axis]+.15*scale]
        return np.ptp(q[:,cross_axis]) if len(q) else np.inf
    bow_sign=1 if end_width(True)<=end_width(False) else -1
    # Local orientation of existing copper grooves, used only as a mask.
    # Select broad ribbed regions instead of every amber highlight.
    src_gray=base.astype(np.float32).mean(2)
    gy,gx=np.gradient(src_gray)
    jx=ndimage.gaussian_filter(gx*gx,3)
    jy=ndimage.gaussian_filter(gy*gy,3)
    jxy=ndimage.gaussian_filter(gx*gy,3)
    coherence=np.sqrt((jx-jy)**2+4*jxy*jxy)/(jx+jy+1e-4)
    warm_src=(base[:,:,0].astype(np.float32)>base[:,:,2].astype(np.float32)+14)&(base[:,:,0].astype(np.float32)>base[:,:,1].astype(np.float32)+4)
    ribbed=warm_src&(coherence>.40)&(jx+jy>12)&(src_gray<185)
    ribbed=ndimage.binary_closing(ribbed,iterations=3)
    labels,_=ndimage.label(ribbed)
    keep=np.zeros_like(ribbed)
    for j,bb in enumerate(ndimage.find_objects(labels),1):
        if bb is None:continue
        hh=bb[0].stop-bb[0].start;ww=bb[1].stop-bb[1].start
        mask=labels[bb]==j
        if min(hh,ww)>=8 and mask.sum()>=90:
            keep[bb]|=mask
    grille_source=np.repeat((keep.astype(np.uint8)*255)[:,:,None],3,axis=2)
    print("Prepared restricted grille feature mask",flush=True)
    def sample(image,src):
        if image is None:return np.zeros((len(src),3),np.float32)
        ih,iw=image.shape[:2]
        sx=np.clip(src[:,0]*iw-.5,0,iw-1)
        sy=np.clip(src[:,1]*ih-.5,0,ih-1)
        x0=sx.astype(np.int32);y0=sy.astype(np.int32)
        x1=np.minimum(x0+1,iw-1);y1=np.minimum(y0+1,ih-1)
        ax=(sx-x0)[:,None];ay=(sy-y0)[:,None]
        return ((image[y0,x0]*(1-ax)+image[y0,x1]*ax)*(1-ay)+
                (image[y1,x0]*(1-ax)+image[y1,x1]*ax)*ay).astype(np.float32)
    classes=panel_classes(pos,faces,old_uv,base)
    for fi,ids in enumerate(faces):
        out=samples(px[ids],w,h)
        if out is None:continue
        yy,xx,bc=out
        src=bc@old_uv[ids]
        old=sample(base,src)
        oldglow=sample(emission,src)
        reference[yy,xx]=np.clip(old,0,255).astype(np.uint8)
        p=bc@centered[ids]
        n=bc@norm[ids]
        n/=np.maximum(np.linalg.norm(n,axis=1,keepdims=True),1e-6)
        # Two distinct alloys. The original image supplies a broad
        # classification hint only; all resulting RGB values are new.
        # Upper/exterior plate faces are silver-gray, the inner spine,
        # vertical structure, lower hull and cavities stay graphite.
        grain=(np.sin(p[:,0]*3191+p[:,1]*2279+p[:,2]*691)*1.5+
               np.sin(p[:,long_axis]*1870+p[:,cross_axis]*37)*1.6)
        r,g,b=old.T
        er,eg,eb=oldglow.T
        luminance=old.mean(1)
        saturation=old.max(1)-old.min(1)
        lateral=np.abs(p[:,cross_axis])
        z=p[:,long_axis]*bow_sign
        # The region's material ID stays constant across every face.
        # Fine grain is subtle; no painted gradients across the center.
        value=(27.,61.,145.)[int(classes[fi])]
        shade=value+grain
        rgb=np.stack([shade*.96,shade,shade*1.045],1)
        # Restrained cyan, restricted to original blue hardware/lenses.
        blue=np.clip((b-r-15)/50,0,1)*np.clip((g-r-5)/32,0,1)
        cyan_light=blue*np.clip((np.maximum(eg,eb)-er-8)/100,0,1)
        blue_mix=blue*.70
        rgb=rgb*(1-blue_mix[:,None])+np.array([18.,76.,114.])*blue_mix[:,None]
        # Warm light is allowed only in upper lateral rear grille zones.
        # Do not propagate old amber lighting across the general hull.
        grille_hint=sample(grille_source,src)[:,0]/255
        warm=np.clip((r-b-12)/50,0,1)*np.clip((r-g-4)/32,0,1)
        top_zone=(p[:,1]>-.025)&(n[:,1]>.28)&(lateral>.065)&(z>-.38)&(z<.10)
        grille=grille_hint*warm*top_zone
        rib=np.mod(p[:,long_axis]*170+p[:,cross_axis]*23,1.0)
        groove=rib<.30
        lip=(rib>=.30)&(rib<.42)
        rib_rgb=np.where(groove[:,None],np.array([23.,26.,30.]),
                  np.where(lip[:,None],np.array([177.,181.,186.]),np.array([139.,145.,152.])))
        rgb=rgb*(1-grille[:,None])+rib_rgb*grille[:,None]
        # Only the recessed gaps emit. The silver rib faces never glow.
        amber_light=grille*np.where(groove,.82,0.)
        e=cyan_light[:,None]*np.array([12.,132.,220.])+amber_light[:,None]*np.array([205.,94.,16.])
        color[yy,xx]=np.clip(rgb,0,255).astype(np.uint8)
        glow[yy,xx]=np.clip(e,0,255).astype(np.uint8)
        occupied[yy,xx]=True
        if fi%100000==0:print("Painted triangles:",fi,flush=True)
    assert occupied.any()
    coverage=float(occupied.mean())
    print("Raster coverage:",coverage,flush=True)
    # The geometry-aware painter uses the reference only to locate the
    # side hangar recesses and apply fresh Lambda M7 stencil artwork.
    painted,emission_mask=paint_markings(Image.fromarray(color,"RGB"),reference,pos,new_uv,faces,custom_glow=glow)
    color=np.array(painted)
    glow=(glow.astype(np.uint16)*np.asarray(emission_mask,dtype=np.uint16)[:,:,None]//255).astype(np.uint8)
    # Four-texel edge dilation protects atlas seams under mip filtering.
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
    color,glow,occupied=bake(old_uv[mapping],uv,new_faces,base,emission,pos[mapping],norm[mapping],4096)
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
