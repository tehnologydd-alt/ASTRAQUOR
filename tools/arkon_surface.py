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

def paint_markings(image, source, pos, uv, faces):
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
    # Crisp independently rasterized stencil, not an enlarged original mark.
    fonts=[Path("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"),
           Path("/usr/share/fonts/truetype/liberation2/LiberationSans-Bold.ttf")]
    fontpath=next((str(p) for p in fonts if p.exists()),None)
    if not fontpath:
        print("M7 marking skipped: no stencil font",flush=True);return image
    font=ImageFont.truetype(fontpath,180)
    label="ARKON-M7"
    box=font.getbbox(label)
    glyph=Image.new("L",(box[2]-box[0]+12,box[3]-box[1]+12))
    ImageDraw.Draw(glyph).text((6-box[0],6-box[1]),label,fill=255,font=font)
    # Large stencil preferred; narrower panels get a proportionate version.
    # Font geometry is generated independently of the original blurred letters.
    count=0
    for side in (-1,1):
        # Consider the visible outer flank only, including the original
        # marking zone in the forward half of the craft.
        forward=tri[:,:,2]
        lateral=tri[:,:,0]*side
        cand=np.flatnonzero(np.logical_and.reduce((
            forward.max(axis=1)>.10,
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
        valid=face_id>=0
        safe=np.maximum(face_id,0)
        lum=tex.mean(2)
        sat=tex.max(2).astype(float)-tex.min(2)
        panel=valid&(np.abs(norm[safe,0])>.48)&(lum<155)&(sat<55)
        white=valid&(lum>160)&(sat<42)
        # Avoid panel gaps, favor dark neutral armor and existing white
        # markings, but do not paint across orange lighting or windows.
        yy,xx=np.indices((H,W))
        chosen=None
        for rw,rh,coverage in ((150,29,.67),(125,25,.64),(100,21,.60)):
            occupied=ndimage.uniform_filter(valid.astype(np.float32),size=(rh+8,rw+8))
            panel_score=ndimage.uniform_filter(panel.astype(np.float32),size=(rh+8,rw+8))
            white_score=ndimage.uniform_filter(white.astype(np.float32),size=(rh+8,rw+8))
            score=panel_score+.65*np.minimum(white_score,.22)
            allowed=(occupied>.985)&(panel_score>coverage)&(xx>W*.64)&(xx<W*.88)&(yy>rh)&(yy<H-rh)
            score[~allowed]=-1
            cy,cx=np.unravel_index(np.argmax(score),score.shape)
            if score[cy,cx]>=0:
                chosen=(rw,rh,cx,cy)
                break
        if chosen is None:
            print("M7 marking skipped, no continuous flank panel:",side,flush=True)
            continue
        rw,rh,cx,cy=chosen
        stencil=np.asarray(glyph.resize((rw,rh),Image.Resampling.LANCZOS),dtype=np.float32)/255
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
            ty,tx,qx,qy=ty[ok],tx[ok],qx[ok],qy[ok]
            visible=face_id[qy,qx]==fi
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
            ground=old*(1-blend)+ground*blend
            ink=np.array([231.,239.,244.])
            atlas[ty,tx]=np.clip(ground*(1-alpha[:,None])+ink*alpha[:,None],0,255).astype(np.uint8)
            applied+=len(tx)
        count+=applied
        print("M7 stencil flank",side,"projection center",int(cx),int(cy),"painted texels",applied,flush=True)
    print("M7 total stencil texels:",count,flush=True)
    return Image.fromarray(atlas,"RGB")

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
        profile=np.where(phase<.19,-32.,np.where(phase<.34,19.,4.))
        amount=ndimage.gaussian_filter(mask.astype(np.float32),.65)*np.clip(grille[bb]*1.4,0,.78)
        relief[bb]+=profile*amount
        rebuilt+=1
    print("M7 re-authored directional grille regions:",rebuilt,flush=True)
    base+=(grain*metal+relief)[:,:,None]
    # Compress burned-out highlights while preserving the white stencil.
    base=base-np.maximum(base-210,0)*.16
    result=Image.fromarray(np.clip(base,0,255).astype(np.uint8),"RGB")
    return paint_markings(result,original,pos,uv,faces)
