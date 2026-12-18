"""Create an independent UV unwrap and editable texture set for ARKON.

The accepted GLB is read-only. xatlas splits vertices at UV seams only.
The old material is transferred to the new charts as a reference/base,
not treated as a new hand-painted texture.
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


def unwrap(pos,faces):
    atlas=xatlas.Atlas()
    atlas.add_mesh(np.ascontiguousarray(pos,np.float32),np.ascontiguousarray(faces,np.uint32))
    pack=xatlas.PackOptions()
    pack.resolution=4096
    pack.padding=4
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


def bake(old_uv,new_uv,faces,base,emission,size):
    assert base is not None
    w=h=size
    color=np.zeros((h,w,3),np.uint8)
    glow=np.zeros_like(color)
    occupied=np.zeros((h,w),bool)
    px=new_uv*np.array([w,h])
    for fi,ids in enumerate(faces):
        out=samples(px[ids],w,h)
        if out is None:continue
        yy,xx,bc=out
        src=bc@old_uv[ids]
        for image,target in ((base,color),(emission,glow)):
            if image is None:continue
            ih,iw=image.shape[:2]
            sx=np.clip(src[:,0]*iw-.5,0,iw-1)
            sy=np.clip(src[:,1]*ih-.5,0,ih-1)
            x0=sx.astype(np.int32);y0=sy.astype(np.int32)
            x1=np.minimum(x0+1,iw-1);y1=np.minimum(y0+1,ih-1)
            ax=(sx-x0)[:,None];ay=(sy-y0)[:,None]
            target[yy,xx]=np.round((image[y0,x0]*(1-ax)+image[y0,x1]*ax)*(1-ay)+
                                  (image[y1,x0]*(1-ax)+image[y1,x1]*ax)*ay).astype(np.uint8)
        occupied[yy,xx]=True
        if fi%100000==0:print("Transferred triangles:",fi,flush=True)
    assert occupied.any()
    coverage=float(occupied.mean())
    print("Raster coverage:",coverage,flush=True)
    # Dilate only across the immediate chart margin; no texture wrapping.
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
         "materials":[{"name":"ARKON_CUSTOM_UV_REFERENCE","pbrMetallicRoughness":{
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
    atlas,mapping,new_faces,uv=unwrap(pos,faces)
    # Keep a square mobile-friendly 4K map, including chart padding.
    color,glow,occupied=bake(old_uv[mapping],uv,new_faces,base,emission,4096)
    Image.fromarray(color,"RGB").save(out/"basecolor_reference.png")
    Image.fromarray(glow,"RGB").save(out/"emissive_reference.png")
    Image.fromarray(occupied.astype(np.uint8)*255,"L").save(out/"uv_coverage.png")
    if atlas.chart_image is not None:
        Image.fromarray(np.asarray(atlas.chart_image)).save(out/"uv_charts.png")
    # Editable mesh with independent UVs and reference textures.
    glb(out/"ARKON-M7-custom-UV.glb",pos[mapping],norm[mapping],uv,new_faces,color,glow)
    # Store the new coordinates and source mapping for repeatable painting.
    np.savez_compressed(out/"uv_mapping.npz",vertex_mapping=mapping,faces=new_faces,uv=uv)
    print("Custom UV assets complete. Source triangles and positions retained.",flush=True)

if __name__=="__main__":
    main()
