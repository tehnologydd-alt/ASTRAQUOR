import numpy as np
from scipy.ndimage import map_coordinates, gaussian_filter
from PIL import Image
from pathlib import Path

N=96
base=Path(__file__).resolve().parents[1]/'app/src/main/assets/nebula'
base.mkdir(parents=True,exist_ok=True)
axis=np.linspace(-1,1,N,dtype=np.float32)
z,y,x=np.meshgrid(axis,axis,axis,indexing='ij')
def noise(rng, scale, coords=None):
    grid=rng.random((scale,scale,scale),dtype=np.float32)
    if coords is None: coords=(z,y,x)
    return map_coordinates(grid, [(v+1)*scale/2 for v in coords],order=1,mode='grid-wrap',prefilter=False)
def ell(cx,cy,cz, sx,sy,sz,ang):
    a=x-cx;b=y-cy;c=z-cz
    u=a*np.cos(ang)+b*np.sin(ang);v=-a*np.sin(ang)+b*np.cos(ang)
    return np.exp(-2.0*((u/sx)**2+(v/sy)**2+(c/sz)**2))
def smooth(a,b,v):
    t=np.clip((v-a)/(b-a),0,1)
    return t*t*(3-2*t)
# Each group has its own geometry: reflection cloud, emission pillars, turbulent arc, dust lane.
profiles=[
 [(-.43,.10,.03,.73,.44,.62,.55),(.08,.26,-.12,.75,.34,.58,-.5),(.38,-.16,.15,.70,.4,.54,-.8),(-.08,-.35,.10,.55,.37,.65,.15)],
 [(-.42,-.20,.05,.50,.83,.52,-.40),(-.03,.15,-.18,.40,.74,.48,-.30),(.37,.30,.14,.52,.66,.48,-.62),(.48,-.24,-.10,.47,.50,.69,.65)],
 [(-.44,.28,-.10,.74,.32,.48,.52),(.04,.40,.02,.79,.34,.55,-.20),(.42,-.10,.12,.5,.77,.61,-.55),(-.08,-.44,-.19,.80,.24,.50,.25)],
 [(-.45,.04,.03,.70,.45,.58,.60),(-.02,.05,-.14,.85,.37,.65,.54),(.43,-.12,.12,.62,.40,.62,.45),(.22,-.42,-.06,.53,.40,.52,.30)]
]
def generate(i):
    rng=np.random.default_rng(7203+i*577)
    wx=(noise(rng,5)-.5)*.30; wy=(noise(rng,5)-.5)*.30; wz=(noise(rng,5)-.5)*.30
    coords=(z+wz,y+wy,x+wx)
    n1=noise(rng,5,coords); n2=noise(rng,10,coords); n3=noise(rng,20,coords); n4=noise(rng,40,coords); n5=noise(rng,76,coords)
    fb=.45*n1+.26*n2+.16*n3+.085*n4+.045*n5
    ridge=1-np.abs(2*n2-1)
    env=np.maximum.reduce([ell(*q) for q in profiles[i]])
    # Smooth but heavily shredded boundaries and multi-scale filaments.
    env*=1-smooth(.82,1,np.sqrt(x*x+y*y+z*z))
    # Density ridges and carving based on the turbulent field.
    raw=env*(.32+2.05*smooth(.37,.70,fb)+.40*smooth(.55,.98,ridge)*smooth(.36,.66,fb))
    density=smooth(.085,.91,raw)
    if i==2:
        cavity=ell(-.08,.01,.0,.48,.43,.80,.0)
        density*=1-.86*cavity
    if i==3:
        # Tangled dark lanes inside thin surrounding gas.
        density*=.65+.35*smooth(.29,.66,n1)
    density=np.clip(density,0,1).astype(np.float32)
    # Directional scattering with a shadow integral and a local normal response.
    # Rays enter from upper-left-front; no reliance on camera movement.
    tau=np.zeros_like(density)
    for j in range(1,25):
        dz=-j*.55; dy=j*.72; dx=-j*.42
        # Sample density at a fixed light direction; linear sample is stable at silhouettes.
        from scipy.ndimage import shift
        tau+=shift(density,(dz,dy,dx),order=1,mode='constant',cval=0,prefilter=False)*.095
    gz,gy,gx=np.gradient(gaussian_filter(density,.65))
    normal=np.clip((-.42*gx+.72*gy-.55*gz)*9,-1,1)
    light=np.clip(.15+.68*np.exp(-tau*1.9)+.30*normal,0,1)
    fil=smooth(.43,.67,fb+.09*(ridge-.5))
    rim=np.clip(np.sqrt(gx*gx+gy*gy+gz*gz)*6,0,1)
    glow=np.clip(.62*fil+.38*rim,0,1)
    rgba=np.stack([density,light,glow,np.ones_like(density)],axis=-1)
    tex=(rgba*255+.5).astype(np.uint8)
    # Clamp at atlas tile seams by duplicating edge voxels.
    tile=N+2
    atlas=np.zeros((8*tile,12*tile,4),np.uint8)
    for k in range(N):
        a=np.pad(tex[k],((1,1),(1,1),(0,0)),mode='edge')
        row,col=divmod(k,12);atlas[row*tile:(row+1)*tile,col*tile:(col+1)*tile]=a
    from scipy.ndimage import maximum_filter
    mask=maximum_filter(atlas[:,:,0],size=3)>0
    atlas[:,:,1:3]=((atlas[:,:,1:3].astype(np.uint16)+4)//8*8).clip(0,255).astype(np.uint8)
    atlas[~mask,1:3]=0
    Image.fromarray(atlas[:,:,:3]).save(base/f'nebula_{i}.png',optimize=True)
    return rgba

def render(volume,i,dist=2.45):
    W,H=640,300
    xx,yy=np.meshgrid(np.linspace(-1,1,W),np.linspace(1,-1,H))
    ray=np.stack([xx*.5*W/H, yy*.5,np.ones_like(xx)],axis=-1)
    ray/=np.linalg.norm(ray,axis=-1,keepdims=True)
    orig=np.array([.12,0,-dist])
    b=np.sum(ray*orig,axis=-1)
    k=b*b-np.dot(orig,orig)+1
    h=np.sqrt(np.maximum(k,0)); lo=np.maximum(0,-b-h);hi=np.maximum(lo,-b+h)
    step=np.where(k>0,(hi-lo)/32,0)
    bg=np.zeros((H,W,3),dtype=np.float32)+np.array([.012,.018,.034])
    rgb=np.zeros_like(bg); a=np.zeros((H,W))
    bright=np.array([[.23,.77,1.],[1.,.32,.19],[.72,.36,1.],[.25,.27,.33]][i])
    shadow=np.array([[.035,.075,.17],[.22,.035,.06],[.09,.025,.22],[.006,.009,.018]][i])
    for j in range(32):
        p=orig+ray*(lo+(j+.5)*step)[...,None]
        idx=[(p[...,c]+1)*.5*(N-1) for c in [2,1,0]]
        d,l,g=[map_coordinates(volume[...,c],idx,order=1,mode='constant',cval=0,prefilter=False) for c in range(3)]
        alpha=1-np.exp(-d*step*(6.5 if i!=3 else 8.))
        lit=np.clip(l*.78+g*.34,0,1)**1.35
        color=shadow+(bright-shadow)*lit[...,None]
        color=color*(.45+.72*l[...,None])+bright*(g*g*.25)[...,None]*(.6 if i==3 else 1.)
        rgb+=(1-a)[...,None]*color*alpha[...,None];a+=(1-a)*alpha
    out=np.clip(rgb+bg*(1-a[...,None]),0,1)
    return Image.fromarray((out*255+.5).astype(np.uint8))
if __name__=='__main__':
    sheet=Image.new('RGB',(1280,600))
    for i in range(4):
        v=generate(i)
        shot=render(v,i)
        sheet.paste(shot,((i%2)*640,(i//2)*300))
    sheet.save(Path.cwd()/'nebula_preview.png')
