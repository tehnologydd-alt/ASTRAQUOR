"""Extract the largest connected hull, preserving original vertex attributes."""
import sys, zipfile, json, struct, io, os
from PIL import Image, ImageFilter, ImageChops
from pathlib import Path
import numpy as np
from scipy.sparse import coo_matrix
from scipy.sparse.csgraph import connected_components
from arkon_surface import reauthor_albedo

archive, output = sys.argv[1:]
raw_materials = os.environ.get('ARKON_RAW_MATERIALS') == '1'
with zipfile.ZipFile(archive) as z:
    names = z.namelist()
    name = next(n for n in names if n.endswith("base_basic_pbr.glb"))
    data = z.read(name)
    emissive = next((n for n in names if n.endswith("texture_emissive.png")), None)
    glow = z.read(emissive) if emissive else None
length = struct.unpack_from("<I", data, 12)[0]
doc = json.loads(data[20:20+length])
binary = bytearray(data[28+length:])
primitive = doc["meshes"][0]["primitives"][0]
def read(i, dtype, width):
    a = doc["accessors"][i]
    v = doc["bufferViews"][a["bufferView"]]
    return np.frombuffer(binary, dtype=dtype, count=a["count"]*width,
        offset=v.get("byteOffset",0)+a.get("byteOffset",0)).reshape(-1,width)
pos = read(primitive["attributes"]["POSITION"], "<f4", 3)
original_uv = read(primitive["attributes"]["TEXCOORD_0"], "<f4", 2)
index_accessor = doc["accessors"][primitive["indices"]]
index_dtype = {5121:"u1",5123:"<u2",5125:"<u4"}[index_accessor["componentType"]]
faces = read(primitive["indices"], index_dtype, 1).reshape(-1,3)
_, welded = np.unique(np.round(pos, 7), axis=0, return_inverse=True)
f = welded[faces]
edges = np.concatenate([f[:,[0,1]], f[:,[1,2]], f[:,[2,0]]])
graph = coo_matrix((np.ones(len(edges),dtype=np.uint8),(edges[:,0],edges[:,1])),shape=(int(welded.max())+1,)*2).tocsr()
_, labels = connected_components(graph,directed=False)
groups = labels[f[:,0]]
main = np.bincount(groups).argmax()
selected = faces[groups==main]
used, inverse = np.unique(selected,return_inverse=True)
assert len(selected)>350000 and len(selected)<500000, "Unexpected hull component"
assert pos[used,1].min()>0.30, "Lower objects included"
# Record original proportions at the agreed 950 m nominal length.
hull_span=np.ptp(pos[used],axis=0)
long_axis=2 if hull_span[2]>=hull_span[0] else 0
cross_axis=0 if long_axis==2 else 2
print("Original hull at 950 m length: L/W/H", [950.,float(950*hull_span[cross_axis]/hull_span[long_axis]),float(950*hull_span[1]/hull_span[long_axis])],flush=True)

# Report raw mesh islands within the selected hull. A baked single mesh
# cannot be safely separated into weapons by name; report actual bounds
# before any destructive edit of its triangles.
raw_edges=np.concatenate([selected[:,[0,1]],selected[:,[1,2]],selected[:,[2,0]]])
raw_graph=coo_matrix((np.ones(len(raw_edges),dtype=np.uint8),(raw_edges[:,0],raw_edges[:,1])),shape=(len(pos),len(pos))).tocsr()
_, raw_labels=connected_components(raw_graph,directed=False)
raw_groups=raw_labels[selected[:,0]]
islands, sizes=np.unique(raw_groups,return_counts=True)
for j in np.argsort(sizes)[-30:][::-1]:
    verts=np.unique(selected[raw_groups==islands[j]])
    bounds=pos[verts]
    print("Hull island",int(islands[j]),"faces",int(sizes[j]),"bounds",np.round(bounds.min(axis=0),5).tolist(),np.round(bounds.max(axis=0),5).tolist())

# Preserve all original UVs and normals; compact the active index stream.
newbin = bytearray()
def append(raw, target=None):
    while len(newbin)%4: newbin.append(0)
    view = {"buffer":0,"byteOffset":len(newbin),"byteLength":len(raw)}
    if target: view["target"]=target
    newbin.extend(raw)
    doc["bufferViews"].append(view)
    return len(doc["bufferViews"])-1
oldviews = list(doc["bufferViews"])
for semantic, idx in primitive["attributes"].items():
    a = doc["accessors"][idx]
    values = read(idx,"<f4",2 if semantic=="TEXCOORD_0" else 3)[used]
    a["bufferView"]=append(values.tobytes(),34962)
    a["byteOffset"]=0
    a["count"]=len(values)
    if "min" in a: a["min"]=values.min(axis=0).tolist()
    if "max" in a: a["max"]=values.max(axis=0).tolist()
a=doc["accessors"][primitive["indices"]]
a.update(bufferView=append(inverse.astype("<u4").tobytes(),34963),byteOffset=0,count=selected.size,componentType=5125)
a.pop("min",None); a.pop("max",None)
# Preserve the original UV layout and improve local contrast before mipmaps.
# Process at native resolution: no fake detail through simple enlargement.
# Limit overshoot so white markings and fine grille edges stay clean.
bay_emission_mask=None
def refine_texture(raw, emissive=False):
    global bay_emission_mask
    src=Image.open(io.BytesIO(raw)).convert("RGB")
    print(("Emissive" if emissive else "Base color")+" texture resolution:",src.size,flush=True)
    # Bound GPU allocation on mobile; retain all source pixels up to 4096.
    if max(src.size)>4096:
        src.thumbnail((4096,4096),Image.Resampling.LANCZOS)
    if emissive:
        # Low intensity spill is suppressed; bright colored cores remain.
        table=[int(round(255*(v/255)**1.22*.78)) for v in range(256)]
        src=src.point(table*3)
        result=src.filter(ImageFilter.UnsharpMask(radius=.75,percent=65,threshold=4))
        if bay_emission_mask is not None:
            mask=bay_emission_mask.resize(result.size,Image.Resampling.LANCZOS).convert("RGB")
            result=ImageChops.multiply(result,mask)
    else:
        result,bay_emission_mask=reauthor_albedo(src,pos,original_uv,selected)
        print("Re-authored ARKON albedo resolution:",result.size,flush=True)
    output=io.BytesIO()
    result.save(output,format="PNG",compress_level=4)
    return output.getvalue()

mat=doc["materials"][primitive.get("material",0)]
def image_index(info):
    return doc["textures"][info["index"]]["source"] if info else -1
base_id=image_index(mat.get("pbrMetallicRoughness",{}).get("baseColorTexture"))
em_id=image_index(mat.get("emissiveTexture"))
for i in sorted(range(len(doc["images"])),key=lambda k: k!=base_id):
    im=doc["images"][i]
    v=oldviews[im["bufferView"]]
    start=v.get("byteOffset",0)
    raw=binary[start:start+v["byteLength"]]
    if not raw_materials and (i==base_id or (i==em_id and not glow)):
        raw=refine_texture(raw,emissive=(i==em_id and i!=base_id))
        im["mimeType"]="image/png"
    im["bufferView"]=append(raw)
if glow:
    doc["images"].append({"bufferView":append(glow if raw_materials else refine_texture(glow,emissive=True)),"mimeType":"image/png"})
    doc["textures"].append({"source":len(doc["images"])-1})
    doc["materials"][0]["emissiveTexture"]={"index":len(doc["textures"])-1}
    doc["materials"][0]["emissiveFactor"]=[1,1,1]
# Remove unused views and remap.
active=sorted({a["bufferView"] for a in doc["accessors"]}|{i["bufferView"] for i in doc["images"]})
remap={v:i for i,v in enumerate(active)}
doc["bufferViews"]=[doc["bufferViews"][i] for i in active]
for a in doc["accessors"]+doc["images"]: a["bufferView"]=remap[a["bufferView"]]
while len(newbin)%4: newbin.append(0)
doc["buffers"][0]["byteLength"]=len(newbin)
header=json.dumps(doc,separators=(",",":")).encode()
header+=b" "*((-len(header))%4)
out=Path(output);out.parent.mkdir(parents=True,exist_ok=True)
out.write_bytes(struct.pack("<4sII",b"glTF",2,28+len(header)+len(newbin))+struct.pack("<I4s",len(header),b"JSON")+header+struct.pack("<I4s",len(newbin),b"BIN\x00")+newbin)
print(f"Extracted {len(selected)} triangles, {len(used)} vertices")
