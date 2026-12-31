"""Generate four irregular, hollow supernova remnant volumes (RGB slice atlases)."""
from pathlib import Path
import numpy as np
from scipy.ndimage import map_coordinates, gaussian_filter, maximum_filter
from PIL import Image
N=96
axis=np.linspace(-1,1,N,dtype=np.float32)
z,y,x=np.meshgrid(axis,axis,axis,indexing='ij')
def smooth(a,b,v):
    t=np.clip((v-a)/(b-a),0,1)
    return t*t*(3-2*t)
def noise(rng,scale,coords):
    return map_coordinates(rng.random((scale,scale,scale),dtype=np.float32),
        [(v+1)*scale/2 for v in coords],order=1,mode='grid-wrap',prefilter=False)
def create(i):
    rng=np.random.default_rng(71941+577*i)
    # Four distinct shell morphologies: lopsided round, elongated, broken, bipolar.
    sx,sy,sz=[(1.02,.84,.97),(.81,1.07,.87),(.99,.90,.76),(.82,1.08,.73)][i]
    a=x/sx;b=y/sy;c=z/sz
    r=np.sqrt(a*a+b*b+c*c)+1e-5
    nx,ny,nz=a/r,b/r,c/r
    unit=(nz,ny,nx)
    large=noise(rng,5,unit);medium=noise(rng,11,unit);fine=noise(rng,27,unit)
    ripple=.68+.12*(large-.5)+.10*np.sin(nx*5+ny*3+i)+.055*np.sin(nz*12+medium*5)
    raw=np.exp(-((r-ripple)/(.072+.041*medium))**2)
    # Tangled shock filaments and gaps, rather than an opaque bubble.
    ridge=1-np.abs(2*medium-1)
    net=smooth(.32,.70,large)*(.32+.68*smooth(.35,.84,ridge))
    shell=raw*net*(.22+.78*smooth(.22,.74,fine))
    internal=np.exp(-((r-(ripple-.17-.09*medium))/.075)**2)*smooth(.57,.86,large)*.52
    if i==1:shell*=.45+.55*smooth(-.3,.7,ny)
    if i==2:shell*=1-.87*smooth(.25,.84,nx)*smooth(-.35,.7,ny)
    if i==3:shell*=.28+.72*smooth(.12,.88,np.abs(ny))
    # An irregular outer shock front and filament knots.
    shock=np.exp(-((r-ripple-.095)/.030)**2)*smooth(.47,.78,medium)*smooth(.33,.62,large)*.57
    density=np.clip((shell+internal+shock)*1.9,0,1)*(1-smooth(.88,1.0,np.sqrt(x*x+y*y+z*z)))
    dz,dy,dx=np.gradient(gaussian_filter(density,.6))
    light=np.clip(.36+.43*medium+.27*np.clip((-.5*dx+.7*dy-.3*dz)*9,-1,1),0,1)
    filament=np.clip(.65*smooth(.45,.79,fine)+.35*smooth(.45,.78,medium),0,1)
    tex=(np.stack([density,light,filament],axis=-1)*255+.5).astype(np.uint8)
    atlas=np.zeros((784,1176,3),np.uint8)
    for k in range(N):
        row,col=divmod(k,12)
        atlas[row*98:(row+1)*98,col*98:(col+1)*98]=np.pad(tex[k],((1,1),(1,1),(0,0)),mode='edge')
    mask=maximum_filter(atlas[:,:,0],size=3)>0
    atlas[:,:,1:3]=((atlas[:,:,1:3].astype(np.uint16)+4)//8*8).clip(0,255).astype(np.uint8)
    atlas[~mask,1:3]=0
    output=Path(__file__).resolve().parents[1]/'app/src/main/assets/nebula'
    output.mkdir(parents=True,exist_ok=True)
    Image.fromarray(atlas).save(output/f'nebula_{i+4}.png',optimize=True)
if __name__=='__main__':
    for i in range(4):create(i)
