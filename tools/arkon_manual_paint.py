"""ARKON-M7 manually authored projection paint maps, revision 145.

Every material boundary and lamp is specified by explicit drawing
coordinates from the approved top/side references. No source image color
classification, automatic panel selection, or automatic decal placement.
The UV baker only transfers these maps onto the mesh.
"""
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageOps

DARK=(57,60,64)
SEAM=(25,28,32)
SILVER=(145,150,156)
MID=(91,96,102)
CYAN=(16,105,158)
CYAN_E=(12,155,242)
AMBER_E=(255,146,35)
BLACK=(0,0,0)
S=3

class Drawing:
    def __init__(self,w,h,background):
        self.image=Image.new("RGB",(w*S,h*S),background)
        self.d=ImageDraw.Draw(self.image)
    def poly(self,points,color,outline=None):
        self.d.polygon([(round(x*S),round(y*S)) for x,y in points],fill=color,outline=outline,width=S)
    def box(self,coords,color):
        self.d.rectangle(tuple(round(x*S) for x in coords),fill=color)
    def ellipse(self,coords,color):
        self.d.ellipse(tuple(round(x*S) for x in coords),fill=color)
    def line(self,points,color,width=1):
        self.d.line([(round(x*S),round(y*S)) for x,y in points],fill=color,width=max(1,round(width*S)))

def top_maps():
    # Manually traced in the straightened top reference: stern x=50,
    # bow x=452, centerline y=206, outer span y=137..275.
    a=Drawing(500,400,DARK);e=Drawing(500,400,BLACK)
    upper=[
        [(51,184),(65,172),(101,158),(136,150),(141,167),(121,180),(80,191),(57,194)],
        [(56,196),(82,191),(112,180),(135,170),(151,180),(146,193),(128,202),(70,203)],
        [(141,164),(151,148),(179,140),(185,165),(174,176),(154,175)],
        [(151,180),(177,172),(185,179),(181,193),(153,196)],
        [(185,167),(199,160),(216,162),(228,171),(219,181),(187,180)],
        [(188,195),(205,182),(235,181),(252,192),(249,203),(193,203)],
        [(230,158),(249,150),(265,149),(268,163),(251,174),(235,172)],
        [(270,150),(302,151),(321,160),(313,177),(275,173),(259,168)],
        [(317,164),(344,158),(373,159),(382,172),(360,186),(331,178)],
        [(266,180),(310,176),(333,185),(327,201),(267,202),(254,194)],
        [(337,185),(370,175),(397,184),(412,195),(401,202),(337,202)],
        [(383,159),(406,169),(434,183),(449,195),(423,192),(397,179)],
        [(418,195),(448,198),(451,203),(418,203)],
    ]
    for points in upper:
        for mirror in (False,True):
            p=[(x,412-y if mirror else y) for x,y in points]
            a.poly(p,SILVER,SEAM)
    # Central structural strips and individual mounting bases.
    a.box((66,203,412,209),MID)
    for x,y,r in [(121,183,8),(121,229,8),(146,205,10),(181,182,6),(181,230,6),(214,197,8),(214,215,8),(242,194,6),(242,218,6),(275,205,13),(345,205,13)]:
        a.ellipse((x-r,y-r,x+r,y+r),DARK)
        a.ellipse((x-r*.58,y-r*.58,x+r*.58,y+r*.58),MID)
    # Four explicitly drawn grille recesses. Silver lamellae on top;
    # warm emission is painted only in the narrow channels.
    for x0,y0,x1,y1 in [(151,148,181,166),(151,246,181,264),(269,147,295,158),(269,254,295,265)]:
        a.box((x0,y0,x1,y1),SEAM)
        for x in range(x0+2,x1-1,4):
            e.line([(x,y0+2),(x,y1-2)],AMBER_E,1.8)
            a.line([(x+1.6,y0+1),(x+1.6,y1-1)],(174,179,184),2.0)
    for points in [[(67,171),(98,160),(110,157)],[(67,241),(98,252),(110,255)],[(391,168),(413,178),(432,188)],[(391,244),(413,234),(432,224)]]:
        a.line(points,CYAN,3);e.line(points,CYAN_E,2)
    return a.image,e.image

def side_maps(side):
    # Same physical coordinates for both sides. x points toward bow,
    # y is height in the previous 1000 x 420 side projection.
    a=Drawing(1000,420,DARK);e=Drawing(1000,420,BLACK)
    for p in [
        [(20,215),(160,208),(217,219),(194,234),(43,235)],
        [(190,208),(275,196),(327,205),(320,228),(234,232)],
        [(299,191),(367,181),(391,198),(375,225),(325,226)],
        [(391,176),(457,176),(488,205),(479,218),(393,216)],
        [(489,201),(524,199),(541,215),(518,228),(488,225)],
        [(624,211),(651,202),(681,211),(663,235),(626,237)],
        [(771,231),(822,226),(881,237),(903,247),(839,250)],
        [(897,245),(958,251),(986,263),(944,263)]
    ]:a.poly(p,SILVER,SEAM)
    # Side reactor: dark external ribs, silver inner structural ring,
    # cyan luminous inner channel. Separate face and emission layers.
    cx,cy=438,245
    a.ellipse((cx-51,cy-47,cx+51,cy+47),SEAM)
    a.ellipse((cx-43,cy-40,cx+43,cy+40),MID)
    a.ellipse((cx-35,cy-33,cx+35,cy+33),SILVER)
    a.ellipse((cx-29,cy-28,cx+29,cy+28),CYAN)
    e.ellipse((cx-29,cy-28,cx+29,cy+28),CYAN_E)
    a.ellipse((cx-20,cy-19,cx+20,cy+19),DARK)
    e.ellipse((cx-20,cy-19,cx+20,cy+19),BLACK)
    for i in range(12):
        t=i*np.pi/6
        a.line([(cx+35*np.cos(t),cy+33*np.sin(t)),(cx+49*np.cos(t),cy+45*np.sin(t))],DARK,5)
    # The measured bay footprint is x=516..624, y=223..288.
    # Upper recessed grille and canopy are independent from the bay mouth.
    a.box((523,222,618,238),SEAM)
    for x in range(527,617,6):
        e.line([(x,225),(x,235)],AMBER_E,2)
        a.line([(x+2,223),(x+2,237)],(156,162,169),2.5)
    a.box((517,239,623,246),MID)
    a.box((523,247,618,275),SEAM)
    a.box((530,251,611,271),(20,24,29))
    # Warm ceiling lamp + reflected wall lighting, not on exterior roof.
    a.box((531,248,610,251),(169,116,61))
    e.box((531,248,610,250),AMBER_E)
    a.poly([(530,252),(538,252),(542,268),(530,272)],(83,58,36))
    a.poly([(603,252),(611,252),(611,272),(599,268)],(83,58,36))
    e.line([(533,254),(535,267)],(101,48,10),2)
    e.line([(608,254),(606,267)],(101,48,10),2)
    a.poly([(525,275),(617,275),(611,288),(530,288)],MID,SEAM)
    a.line([(549,286),(558,275)],(170,144,97),1)
    a.line([(592,286),(583,275)],(170,144,97),1)
    # Marked forward and aft cyan light channels; lower cooling fins.
    for coords in [(43,229,153,233),(841,253,930,258)]:
        a.box(coords,CYAN);e.box(coords,CYAN_E)
    for x in range(648,691,8):
        a.line([(x,274),(x-3,285)],CYAN,3)
        e.line([(x,275),(x-3,284)],CYAN_E,2)
    # One compact mirrored stencil at the measured common panel center.
    # Rotate in physical panel coordinates (bowward-down 6 degrees).
    font=ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",16*S)
    text="Λ M7"
    bbox=font.getbbox(text)
    glyph=Image.new("L",(bbox[2]-bbox[0]+4*S,bbox[3]-bbox[1]+4*S))
    ImageDraw.Draw(glyph).text((2*S-bbox[0],2*S-bbox[1]),text,font=font,fill=255)
    if side>0:glyph=ImageOps.mirror(glyph)
    glyph=glyph.rotate(-6,resample=Image.Resampling.BICUBIC,expand=True)
    a.image.paste((233,239,244),(721*S-glyph.width//2,246*S-glyph.height//2),glyph)
    return a.image,e.image

def paint_maps():
    return top_maps(),side_maps(-1),side_maps(1)
