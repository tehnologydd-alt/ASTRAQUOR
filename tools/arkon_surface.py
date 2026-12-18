"""Re-author M7 surface details without changing the source UVs or mesh."""
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter
from scipy import ndimage
from pathlib import Path

def _tri_samples(tri, width, height):
    lo=np.maximum(np.floor(tri.min(0)).astype(int),0)
    hi=np.minimum(np.ceil(tri.max(0)).astype(int),[width-1,height-1])
    if np.any(hi<lo): return None
    a,b,c=tri
    u=b-a;v=c-a
    det=u[0]*v[1]-u[1]*v[0]
    if abs(det)<1e-9:return None
    yy,xx=np.mgrid[lo[1]:hi[1]+1,lo[0]:hi[0]+1]
    dx=xx+.5-a[0];dy=yy+.5-a[1]
    s=(dx*v[1]-dy*v[0])/det
    t=(u[0]*dy-u[1]*dx)/det
    ok=(s>=-1e-5)&(t>=-1e-5)&(s+t<=1.00001)
    if not ok.any():return None
    return yy[ok],xx[ok],np.stack([1-s[ok]-t[ok],s[ok],t[ok]],axis=1)

def _paint_bay(atlas, emission, tex, face_id, depth, local, proj, uv, faces, side, custom_glow=None):
    """Repaint the existing amber side bay as an apparent recessed opening.
    Use the actual visible flank, and never alter the mesh or its UVs."""
    H,W=face_id.shape
    valid=face_id>=0
    rgb=tex.astype(np.float32)
    r,g,b=rgb[:,:,0],rgb[:,:,1],rgb[:,:,2]
    amber=valid&(r>96)&(r>g*1.13)&(g>b*1.17)
    yy,xx=np.indices((H,W))
    # Existing cargo openings are between nose and central side reactor,
    # on the lower flank. Do not select the nose lamps or stern exhaust.
    region=(xx>W*.515)&(xx<W*.80)&(yy>H*.39)&(yy<H*.79)
    amber &= region
    islands=ndimage.binary_closing(amber,iterations=2)
    islands=ndimage.binary_fill_holes(islands)&valid&region
    labels,_=ndimage.label(islands)
    candidates=[]
    for idx,bb in enumerate(ndimage.find_objects(labels),1):
        if bb is None:continue
        h=bb[0].stop-bb[0].start;w=bb[1].stop-bb[1].start
        if not (30<=w<=155 and 12<=h<=65 and 1.10<=w/h<=5.8):continue
        mask=labels[bb]==idx
        fill=float(mask.mean())
        if fill<.35 or valid[bb].mean()<.96:continue
        # Favor a broad existing amber opening over narrow lighting strips.
        score=float(mask.sum())*fill*(1.0-min(abs((bb[1].start+w*.5)/W-.635),.3))
        candidates.append((score,bb,w,h))
    if not candidates:
        print("M7 bay skipped: no suitable amber opening on flank",side,flush=True)
        return
    _,bb,w,h=max(candidates,key=lambda x:x[0])
    x0=bb[1].start;y0=bb[0].start
    ah,aw=atlas.shape[:2]
    ids0=np.unique(face_id[bb]);applied=0
    for fi in ids0[ids0>=0]:
        ids=faces[fi]
        sample=_tri_samples(uv[ids]*[aw,ah],aw,ah)
        if sample is None:continue
        ty,tx,bc=sample
        q=bc@proj[ids]
        qx=np.floor(q[:,0]).astype(int);qy=np.floor(q[:,1]).astype(int)
        keep=(qx>=x0)&(qx<x0+w)&(qy>=y0)&(qy<y0+h)
        if not keep.any():continue
        ty,tx,qx,qy,bc,q=ty[keep],tx[keep],qx[keep],qy[keep],bc[keep],q[keep]
        d=(bc@local[ids,0])*side
        keep=(face_id[qy,qx]>=0)&(d>=depth[qy,qx]-.0018)
        if not keep.any():continue
        ty,tx,q=ty[keep],tx[keep],q[keep]
        u=(q[:,0]-x0)/w;v=(q[:,1]-y0)/h
        # A dark back wall, inset trapezoidal ceiling and floor, and
        # converging runway lines suggest volume in the original flat atlas.
        left=.08+.19*(1-v);right=1-left
        back=(u>left)&(u<right)&(v>.23)&(v<.72)
        floor=(v>=.72)&(u>left)&(u<right)
        ceil=(v<=.23)&(u>left)&(u<right)
        edge=np.minimum(np.minimum(u,1-u),np.minimum(v,1-v))
        wall=18+14*np.clip(v,0,1)
        tone=np.stack([wall*.80,wall*.95,wall*1.12],1)
        tone[back]=[11,16,22]
        floor_t=np.clip((v-.72)/.28,0,1)
        tone[floor]=np.stack([28+28*floor_t,34+30*floor_t,40+32*floor_t],1)[floor]
        tone[ceil]=[10,13,19]
        # Warm edge rails, not a full-area luminous orange rectangle.
        rail=(edge<.075)
        tone[rail]=[65,69,74]
        bevel=(edge>=.075)&(edge<.10)
        tone[bevel]=[117,122,128]
        tracks=floor&((np.abs(u-(.42-.12*floor_t))<.014)|(np.abs(u-(.58+.12*floor_t))<.014))
        tone[tracks]=[146,126,84]
        # Lamp strip under the canopy, inside the opening. The outer
        # roof, sill and exterior frame receive no orange emissive paint.
        inner_lamps=(u>.16)&(u<.84)&(v>.19)&(v<.255)
        tone[inner_lamps]=[165,125,72]
        spill=(u>.13)&(u<.87)&(v>=.255)&(v<.47)&(~inner_lamps)
        k=np.clip((.47-v[spill])/.215,0,1)
        tone[spill]+=k[:,None]*np.array([35.,19.,4.])
        alpha=np.clip(edge*65,0,.96)
        old=atlas[ty,tx].astype(np.float32)
        atlas[ty,tx]=np.clip(old*(1-alpha[:,None])+tone*alpha[:,None],0,255).astype(np.uint8)
        # Suppress old emissive pixels inside the apparent cavity.
        # Existing external illumination stays unchanged.
        keep_light=np.where(rail|inner_lamps,.64,.09)
        if custom_glow is None:
            emission[ty,tx]=np.minimum(emission[ty,tx],np.round(255*(1-alpha*(1-keep_light))).astype(np.uint8))
        else:
            # Independent warm lighting inside the selected bay only.
            power=np.where(inner_lamps,.88,np.where(spill,.10*np.clip((.47-v)/.215,0,1),0.0))
            fresh=power[:,None]*np.array([208.,105.,22.])
            custom_glow[ty,tx]=np.clip(custom_glow[ty,tx]*(1-alpha[:,None])+fresh*alpha[:,None],0,255).astype(np.uint8)
        applied+=len(tx)
    print("M7 recessed bay flank",side,"projection bounds",x0,y0,w,h,"painted texels",applied,flush=True)

def paint_markings(image, source, pos, uv, faces, custom_glow=None):
    """Find a continuous dark forward flank using real projected hull
    triangles. Draw fresh stencil letters in that panel's original UVs.
    Never change hull geometry or paint an unverified disconnected panel."""
    points=pos[faces]
    lo=points.min(axis=(0,1));hi=points.max(axis=(0,1));span=hi-lo
    axis=2 if span[2]>=span[0] else 0
    cross=0 if axis==2 else 2
    l=span[axis];center=(lo+hi)/2
    p=pos-center
    def end_width(high):
        keep=points[:,:,axis]>hi[axis]-.15*l if high else points[:,:,axis]<lo[axis]+.15*l
        a=points[:,:,cross][keep]
        return np.ptp(a) if len(a) else np.inf
    sign=1 if end_width(True)<=end_width(False) else -1
    local=np.stack([(p[:,cross] if axis==2 else -p[:,cross])*sign,p[:,1],p[:,axis]*sign],1)/l
    tri=local[faces]
    norm=np.cross(tri[:,1]-tri[:,0],tri[:,2]-tri[:,0])
    norm/=np.maximum(np.linalg.norm(norm,axis=1,keepdims=True),1e-12)
    W,H=1000,420
    # Exact side projection in length-normalized coordinates.
    proj=np.stack([(local[:,2]+.5)*W,(.21-local[:,1])*W],1)
    uvpx=uv*np.array([source.shape[1],source.shape[0]])
    atlas=np.asarray(image).copy()
    ah,aw=atlas.shape[:2]
    emission=np.full((ah,aw),255,np.uint8)
    # Crisp independently rasterized stencil, not an enlarged original mark.
    fonts=[Path("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"),
           Path("/usr/share/fonts/truetype/liberation2/LiberationSans-Bold.ttf")]
    fontpath=next((str(p) for p in fonts if p.exists()),None)
    if not fontpath:
        print("M7 marking skipped: no stencil font",flush=True);return image,Image.new("L",image.size,255)
    font=ImageFont.truetype(fontpath,180)
    label="Λ M7"
    box=font.getbbox(label)
    glyph=Image.new("L",(box[2]-box[0]+12,box[3]-box[1]+12))
    ImageDraw.Draw(glyph).text((6-box[0],6-box[1]),label,fill=255,font=font)
    # Large stencil preferred; narrower panels get a proportionate version.
    # Font geometry is generated independently of the original blurred letters.
    count=0
    views=[]
    for side in (-1,1):
        # Consider the visible outer flank only, including the original
        # marking zone in the forward half of the craft.
        forward=tri[:,:,2]
        lateral=tri[:,:,0]*side
        cand=np.flatnonzero(np.logical_and.reduce((
            forward.max(axis=1)>.015,
            forward.min(axis=1)<.46,
            lateral.max(axis=1)>.045,
        )))
        depth=np.full((H,W),-np.inf,np.float32)
        face_id=np.full((H,W),-1,np.int32)
        tex=np.zeros((H,W,3),np.uint8)
        for fi in cand:
            ids=faces[fi]
            sample=_tri_samples(proj[ids],W,H)
            if sample is None:continue
            yy,xx,bc=sample
            d=(bc@local[ids,0])*side
            take=d>depth[yy,xx]
            if not take.any():continue
            yy,xx,bc,d=yy[take],xx[take],bc[take],d[take]
            p=(bc@uvpx[ids]).astype(int)
            p[:,0]=p[:,0].clip(0,source.shape[1]-1);p[:,1]=p[:,1].clip(0,source.shape[0]-1)
            depth[yy,xx]=d;face_id[yy,xx]=fi;tex[yy,xx]=source[p[:,1],p[:,0]]
        _paint_bay(atlas,emission,tex,face_id,depth,local,proj,uv,faces,side,custom_glow)
        valid=face_id>=0
        safe=np.maximum(face_id,0)
        lum=tex.mean(2)
        sat=tex.max(2).astype(float)-tex.min(2)
        panel=valid&(np.abs(norm[safe,0])>.48)&(lum<155)&(sat<55)
        white=valid&(lum>160)&(sat<42)
        views.append((side,depth,face_id,panel,white))
    # Select ONE shared physical center and footprint valid on both sides.
    # The text must not shift independently as source brightness changes.
    yy,xx=np.indices((H,W))
    chosen=None
    for rw,rh,coverage in ((125,25,.60),(100,21,.57),(84,19,.52)):
        scores=[]
        for side,depth,face_id,panel,white in views:
            occupied=ndimage.uniform_filter((face_id>=0).astype(np.float32),size=(rh+8,rw+8))
            ps=ndimage.uniform_filter(panel.astype(np.float32),size=(rh+8,rw+8))
            ws=ndimage.uniform_filter(white.astype(np.float32),size=(rh+8,rw+8))
            score=ps+.32*np.minimum(ws,.22)
            allowed=(occupied>.98)&(ps>coverage)&(xx>680)&(xx<780)&(yy>rh)&(yy<H-rh)
            score[~allowed]=-10
            scores.append(score)
        joint=np.minimum(scores[0],scores[1])-.95*np.abs(yy-242)/H-.85*np.abs(xx-726)/W
        cy,cx=np.unravel_index(np.argmax(joint),joint.shape)
        if joint[cy,cx]>=0:
            chosen=(rw,rh,cx,cy)
            break
    if chosen is None:
        print("M7 marking skipped: no symmetric continuous panel",flush=True)
        return Image.fromarray(atlas,"RGB"),Image.fromarray(emission,"L")
    for side,depth,face_id,panel,white in views:
        rw,rh,cx,cy=chosen
        # Keep the former strip footprint to erase the old lettering, but
        # render only the compact Lambda M7 symbol with natural proportions.
        glyph_h=max(1,round(rh*.66))
        glyph_w=min(round(rw*.70),round(glyph.width/glyph.height*glyph_h))
        stencil=np.zeros((rh,rw),np.float32)
        gx0=(rw-glyph_w)//2;gy0=max(0,(rh-glyph_h)//2-2)
        stencil[gy0:gy0+glyph_h,gx0:gx0+glyph_w]=np.asarray(
            glyph.resize((glyph_w,glyph_h),Image.Resampling.LANCZOS),dtype=np.float32)/255
        x0=cx-rw//2;y0=cy-rh//2
        region=face_id[y0-3:y0+rh+3,x0-3:x0+rw+3]
        paint_ids=np.unique(region[region>=0])
        applied=0
        for fi in paint_ids:
            ids=faces[fi]
            sample=_tri_samples(uv[ids]*[aw,ah],aw,ah)
            if sample is None:continue
            ty,tx,bc=sample
            q=bc@proj[ids]
            qx=q[:,0].astype(int);qy=q[:,1].astype(int)
            ok=(qx>=x0-3)&(qx<x0+rw+3)&(qy>=y0-3)&(qy<y0+rh+3)
            if not ok.any():continue
            ty,tx,qx,qy,bc=ty[ok],tx[ok],qx[ok],qy[ok],bc[ok]
            d=(bc@local[ids,0])*side
            visible=(face_id[qy,qx]>=0)&(d>=depth[qy,qx]-.0018)
            if not visible.any():continue
            ty,tx,qx,qy=ty[visible],tx[visible],qx[visible],qy[visible]
            gx=qx-x0;gy=qy-y0
            inside=(gx>=0)&(gx<rw)&(gy>=0)&(gy<rh)
            alpha=np.zeros(len(tx),np.float32)
            # Opposite flanks use mirrored projection so text reads correctly.
            ix=gx[inside] if side<0 else rw-1-gx[inside]
            alpha[inside]=stencil[gy[inside],ix]
            old=atlas[ty,tx].astype(np.float32)
            # Dark paint strip, covering any old distorted letters only
            # within the newly selected panel, then clean stencil on top.
            shade=np.clip(old.mean(1)*.30+36,38,67)
            ground=np.stack([shade*.93,shade,shade*1.10],1)
            border=np.minimum(np.minimum(gx+3,rw+2-gx),np.minimum(gy+3,rh+2-gy))
            blend=np.clip(border/2,0,1)[:,None]*.94
            ground=old if custom_glow is not None else old*(1-blend)+ground*blend
            ink=np.array([231.,239.,244.])
            atlas[ty,tx]=np.clip(ground*(1-alpha[:,None])+ink*alpha[:,None],0,255).astype(np.uint8)
            applied+=len(tx)
        count+=applied
        print("M7 stencil flank",side,"projection center",int(cx),int(cy),"painted texels",applied,flush=True)
    print("M7 total stencil texels:",count,flush=True)
    return Image.fromarray(atlas,"RGB"),Image.fromarray(emission,"L")

def reauthor_albedo(src,pos,uv,faces):
    """4K material atlas: preserve large original color areas and add
    independently generated machining, panel edge and grille definition."""
    original=np.asarray(src.convert("RGB"))
    target=(4096,4096) if src.width==src.height and src.width<4096 else src.size
    src=src.resize(target,Image.Resampling.LANCZOS)
    # Use bounded high-frequency residual from the original panel details.
    base=np.asarray(src,dtype=np.float32)
    lum=base.mean(2)
    hi=base.max(2);lo=base.min(2)
    saturation=(hi-lo)/np.maximum(hi,1)
    warm=(base[:,:,0]>base[:,:,1]*1.13)&(base[:,:,1]>base[:,:,2]*1.06)
    metal=(1-np.clip((saturation-.12)/.48,0,1))*np.clip((lum-18)/42,0,1)
    metal*=1-np.clip((lum-145)/80,0,1)
    fine=np.asarray(src.filter(ImageFilter.GaussianBlur(1.15)),dtype=np.float32)
    broad=np.asarray(src.filter(ImageFilter.GaussianBlur(3.1)),dtype=np.float32)
    # Rebuild existing edges with clear dark grooves and bright bevels.
    detail=np.clip((base-fine)*1.35+(base-broad)*.62,-34,34)
    base+=detail
    del fine,broad,detail
    # New high-resolution brushed alloy, independent of old atlas detail.
    rng=np.random.default_rng(707)
    h,w=lum.shape
    grain=rng.normal(0,1,(h,w)).astype(np.float32)
    brush=ndimage.gaussian_filter(grain,sigma=(.55,3.8))
    brush/=max(float(brush.std()),.01)
    grain=grain*1.7+brush*3.1
    # Strengthen small copper grille ribs using local directional structure;
    # limit to dark copper so the glowing amber panels remain untouched.
    gy,gx=np.gradient(lum)
    jx=ndimage.gaussian_filter(gx*gx,4)
    jy=ndimage.gaussian_filter(gy*gy,4)
    jxy=ndimage.gaussian_filter(gx*gy,4)
    coherence=np.sqrt((jx-jy)**2+4*jxy*jxy)/(jx+jy+1e-4)
    grille=warm*np.clip((145-lum)/70,0,1)*np.clip((coherence-.35)/.55,0,1)*np.clip((jx+jy-6)/55,0,1)
    # Rebuild thin grooves on the actual directional grille islands.
    # Preserve each grille's footprint, infer the rib direction from its
    # local gradients, and paint a fresh high-resolution rib profile.
    ridge=lum-ndimage.gaussian_filter(lum,1.25)
    relief=np.clip(ridge*1.7,-27,27)*grille
    islands=ndimage.binary_closing(grille>.17,iterations=2)
    islands=ndimage.binary_fill_holes(islands)&warm&(lum<164)
    labels,nlabels=ndimage.label(islands)
    rebuilt=0
    for idx,bb in enumerate(ndimage.find_objects(labels),1):
        if bb is None:continue
        mask=labels[bb]==idx
        area=int(mask.sum())
        if area<220 or area>160000 or min(mask.shape)<7:continue
        xx,yy=np.meshgrid(np.arange(mask.shape[1],dtype=np.float32),np.arange(mask.shape[0],dtype=np.float32))
        weight=grille[bb]*mask
        if weight.sum()<8:continue
        a=float((jx[bb]*weight).sum()- (jy[bb]*weight).sum())
        b=float(2*(jxy[bb]*weight).sum())
        theta=.5*np.arctan2(b,a)
        direction=xx*np.cos(theta)+yy*np.sin(theta)
        # Bounded spacing, so no visually noisy moire at normal flight distance.
        period=float(np.clip(np.sqrt(area)/10,5,12))
        phase=np.mod(direction,period)/period
        # Distinct dark recess, narrow illuminated lip, broad metal rib
        # and a secondary shadow on its opposite edge.
        profile=np.select([phase<.26,phase<.34,phase<.76,phase<.91],[-56.,30.,9.,-16.],default=-35.)
        amount=ndimage.gaussian_filter(mask.astype(np.float32),.60)*np.clip(grille[bb]*1.8,0,.90)
        relief[bb]+=profile*amount
        rebuilt+=1
    print("M7 re-authored directional grille regions:",rebuilt,flush=True)
    base+=(grain*metal+relief)[:,:,None]
    # Deepen existing narrow seams without crushing the entire dark hull.
    seam=np.clip(-ridge-2,0,15)*metal*.32
    base-=seam[:,:,None]
    # Compress burned-out highlights while preserving the white stencil.
    base=base-np.maximum(base-210,0)*.16
    result=Image.fromarray(np.clip(base,0,255).astype(np.uint8),"RGB")
    return paint_markings(result,original,pos,uv,faces)
