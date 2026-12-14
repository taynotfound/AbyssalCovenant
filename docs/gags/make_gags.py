# Vorschau der Leerlauf-Gags für das README – baut die Zeitabläufe aus Renderer.kt mit denselben Sprites nach.
import re, math, sys
from PIL import Image, ImageDraw, ImageFont
import os
ROOT=os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
D=ROOT+'/app/src/main/java/de/taymaerz/abyssal/'
src=open(D+'Sprites.kt').read()+open(D+'SpriteArt.kt').read()
PAL={m.group(1):int(m.group(2),16) for m in re.finditer(r"'(.)' to 0x([0-9A-F]{8})",src)}
SPR={m.group(1):[list(r) for r in m.group(2).strip('\n').split('\n')] for m in re.finditer(r'"(\w+)" to """\n(.*?)"""',src,re.S)}
def rgb(ch): v=PAL[ch]; return ((v>>16)&255,(v>>8)&255,v&255)
def content(g): return [y for y in range(len(g)) if any(c!='.' for c in g[y])]
def span(g):
    ys=content(g); top,bot=ys[0],ys[-1]; return top, top+max(2,(bot-top+1)*2//5)-1
def tf(g,t):
    h=len(g); w=len(g[0])
    if t=='breath':
        b=content(g)[-1]; lt=b-2
        return [g[y-1][:] if 1<=y<lt else (['.']*w if y==0 else g[y][:]) for y in range(h)]
    if t=='settle':
        top,he=span(g); out=[]
        for y in range(h):
            if y==top: out.append(['.']*w)
            elif top+1<=y<=he+1:
                r=g[y-1][:]
                for x in range(w):
                    if r[x]=='.': r[x]=g[y][x] if y==he+1 else '.'
                out.append(r)
            else: out.append(g[y][:])
        return out
    if t=='nohead': top,he=span(g); return [['.']*w if top<=y<=he else g[y][:] for y in range(h)]
    if t=='headonly': top,he=span(g); return [g[y][:] if top<=y<=he else ['.']*w for y in range(h)]
    if t=='rotR': return [[g[h-1-x][y] for x in range(h)] for y in range(w)]
    if t=='rotL': return [[g[x][w-1-y] for x in range(h)] for y in range(w)]
    return g
def get(name):
    p=name.split('#'); g=[r[:] for r in SPR[p[0]]]
    for t in p[1:]: g=tf(g,t)
    return g
def top(name): return content(get(name))[0]
def headdrop(name): g=get(name); return content(g)[-1]-span(g)[1]

S=4; CW=34; CH=36
class Cell:
    def __init__(s,img,cx,cy): s.img=img; s.cx=cx; s.cy=cy
    def px(s,x,y,col,size=1):
        x=int(round(x)); y=int(round(y))
        for a in range(size):
            for b in range(size):
                X=s.cx+x+a; Y=s.cy+y+b
                if 0<=X-s.cx<CW and 0<=Y-s.cy<CH:
                    s.img.paste(col if isinstance(col,tuple) else rgb(col),(X*S,Y*S,X*S+S,Y*S+S))
    def blit(s,name,ox,oy,flip=False):
        g=get(name)
        for y,r in enumerate(g):
            for x,ch in enumerate(r):
                if ch=='.': continue
                s.px(ox+(15-x if flip else x),oy+y,ch)
    def dot(s,ox,oy,dx,dy,ch,w=1,h=1,flip=False):
        x=16-dx-w if flip else dx
        for a in range(w):
            for b in range(h): s.px(ox+x+a,oy+dy+b,ch)
    def shadow(s,x,y):
        for dx in range(-4,5): s.px(x+dx,y,(28,20,26))
U=16  # Kunstpixel je Feld
sin=math.sin; cos=math.cos; PI=math.pi

def creature(cell,base,gag,t,bony=False,face=1):
    """Spiegelt drawCreature: Rumpf, Kopf, Partikel."""
    flip=face<0; dir=-1 if flip else 1
    frame=base; head=None; hdx=hdy=0; hflip=False; hop=0; gdy=0; gdx=0
    fx={}
    if gag=='KOPFWURF':
        frame=base+'#nohead'; head=base+'#headonly'
        u=min(1,max(0,(t-0.15)/1.1)); hdy=-4*13*u*(1-u)-(1 if t<0.15 else 0); hdx=sin(u*PI)*2*dir
        hflip=0.01<u<0.99 and int(t*9)%2==1
        if 1.25<=t<=1.4: gdy=1
    elif gag=='KOPFLOS':
        frame=base+'#nohead'; head=base+'#headonly'; d=headdrop(base)
        if t<0.45: u=t/0.45; hdy=d*u*u; hdx=3*u*dir; hflip=int(t*12)%2==1
        elif t<0.65: u=(t-0.45)/0.2; hdy=d-8*u*(1-u); hdx=(3+u)*dir
        elif t<1.8: hdy=d; hdx=4*dir; flip=int(t*2.8)%2==1
        elif t<2.25: u=(t-1.8)/0.45; hdy=d*(1-u)-28*u*(1-u); hdx=4*(1-u)*dir; hflip=int(t*10)%2==1
        elif t<2.4: hop=2
    elif gag=='DRIBBELN':
        frame=base+'#nohead'; head=base+'#headonly'; d=headdrop(base)
        if t<0.4: u=t/0.4; hdy=d*u*u; hdx=3*u*dir
        elif t<2.2:
            u=(t-0.4)/0.6; b=int(u); f=u-b; hg=[7,5,3][b] if b<3 else 0
            hdy=d-4*hg*f*(1-f); hdx=3*dir; gdy=1 if f<0.12 else 0; hflip=b%2==1
        elif t<2.7: u=(t-2.2)/0.5; hdy=d*(1-u)-24*u*(1-u); hdx=3*(1-u)*dir
        else: hop=1
    elif gag=='PIROUETTE':
        flip=int(t*10)%2==1
        if t>0.65: hop=max(0,sin((t-0.65)/0.25*PI))*3
    elif gag=='HINFALLEN':
        if t<0.15: hop=1
        elif t<1.3: frame=base+('#rotL' if flip else '#rotR'); gdy=3; fx['dizzy']=t>0.35
        elif t<1.55: hop=max(0,sin((t-1.3)/0.25*PI))*3
    elif gag=='TANZ': hop=abs(sin(t*PI*2.5))*3; flip=int(t*2.5)%2==1
    elif gag=='EINSCHLAFEN':
        if t<0.8: frame=base+('#breath' if t%0.4<0.2 else '#settle')
        elif t<2.4: frame=base+('#rotL' if flip else '#rotR'); gdy=3; fx['zz']=1
        elif t<2.6: hop=4; fx['alarm']=1
        else: flip=int(t*7)%2==1
    elif gag=='NIESEN':
        if t<0.6: frame=base+'#breath'; gdx=-dir*(2 if t>0.3 else 1)
        elif t<0.75: gdx=2*dir; hop=1; fx['sneeze']=t-0.6
        elif t<1.1: fx['sneeze']=t-0.6
        else: flip=int(t*8)%2==1
    elif gag=='FURZ':
        if t<0.3: frame=base+'#breath'
        if t>=0.3: fx['fart']=t-0.3
        if 0.3<=t<=0.55: hop=3
        if 0.55<=t<=1.1: flip=not flip
        if t>1.1: gdx=(1 if sin(t*30)>0 else 0)*dir
    elif gag=='JUBEL':
        hop=abs(sin(t*PI*3.2))*4; flip=int(t*3.2)%2==1; fx['confetti']=t
        if bony: frame=base+'#nohead'; head=base+'#headonly'; hdy=-hop*0.8
    elif gag=='ZITTERN':
        j=int(t*28)%2; gdx=j; fx['sweat']=t
        if bony: frame=base+'#nohead'; head=base+'#headonly'; hdx=-j
    elif gag=='MAGEN':
        if t<0.5: frame=base+'#breath'; gdx=1 if sin(t*40)>0 else 0
        else: fx['thought']=t
    elif gag=='KRUEMEL':
        fx['crumbs']=t
        if t>1.4: flip=int(t*5)%2==1
    elif gag=='SCHMOLLEN':
        flip=not flip; fx['cloud']=t
        if 0.8<=t<=0.95: gdx=dir
        if t>0.85: fx['pebble']=t-0.85
    elif gag=='HEULEN':
        frame=base+'#nohead'; head=base+'#headonly'
        up=t/0.3 if t<0.3 else ((1.8-t)/0.3 if t>1.5 else 1); hdy=-up; hdx=-dir*up
        if 0.3<=t<=1.5: fx['howl']=t-0.3
    elif gag=='SCHWITZEN':
        fx['sweat']=t; fx['steam']=t
        if 0.5<=t<=1.3: flip=int(t*9)%2==1
    elif gag=='ATMEN_ALT':
        frame=base if (t*0.8)%2<1 else base+'#breath'
    elif gag=='ATMEN_NEU':
        q=(t*0.8)%2; frame=base if q<0.9 else (base+'#breath' if q<1.6 else (base+'#settle' if q<1.85 else base))
    X=9; FEET=CH-4
    cell.shadow(X+8,FEET)
    ox=X+round(gdx); oy=FEET-15-round(hop)+gdy
    cell.blit(frame,ox,oy,flip)
    if head: cell.blit(head,ox+round(hdx),oy+round(hdy),flip!=hflip)
    situation(cell,base,X+8,ox,oy,dir,t,fx)
    return ox,oy

def stars(cell,x,y,t,r=3.5):
    for n in range(3):
        a=t*6+n*2.1; cell.px(x+cos(a)*r,y+sin(a)*1.3,'U' if n==1 else 'y')
def snore(cell,x,y,t):
    k=t*1.2%1; cell.blit('zz',x-6+(1 if k>0.5 else 0),y-10-k*5)
def situation(cell,base,x,ox,oy,dir,t,fx):
    tp=top(base); fl=dir<0
    if fx.get('dizzy'): stars(cell,x,oy+8,t)
    if fx.get('zz'): snore(cell,x,oy+10,t)
    if fx.get('alarm'):
        ty=tp-5; cell.dot(ox,oy,8,ty,'k',3,6); cell.dot(ox,oy,9,ty+1,'y',1,2); cell.dot(ox,oy,9,ty+4,'y')
    if 'sneeze' in fx:
        sz=fx['sneeze']
        for n in range(6):
            d=0.18+sz*(1.1+n*0.25); cell.px(x+dir*d*U,oy+5+n%3+(n-2)*sz*0.12*U,'j' if n%2==0 else 'W')
    if 'fart' in fx:
        f=fx['fart']; r=(0.06+f*0.22)*U; bx=x-dir*(0.25+f*0.1)*U; by=oy+11-f*0.2*U
        for n in range(6):
            a=n*1.05+f*2; cell.px(bx+cos(a)*r,by+sin(a)*r*0.7,'qZz'[n%3],2 if f<0.5 else 1)
    if 'confetti' in fx:
        c=fx['confetti']
        for n in range(6):
            f=(c*0.9+n*0.17)%1; cell.px(x+(((n*37)%11)-5)*0.8+sin(c*4+n)*0.8,oy+tp-6+f*12,'RyBZPO'[n])
    if 'sweat' in fx:
        f=(fx['sweat']*1.6)%1; cell.dot(ox,oy,12,tp+1+int(f*4),'j',flip=fl)
        if f>0.5: cell.dot(ox,oy,3,tp+2+int(f*3),'j',flip=fl)
    if 'thought' in fx:
        th=fx['thought']; cell.dot(ox,oy,11,tp-1,'w',flip=fl)
        if th>0.7: cell.dot(ox,oy,12,tp-3,'w',2,2,flip=fl)
        if th>0.9:
            cell.dot(ox,oy,10,tp-10,'k',7,6,flip=fl); cell.dot(ox,oy,11,tp-9,'w',5,4,flip=fl)
            cell.dot(ox,oy,12,tp-8,'T',2,2,flip=fl); cell.dot(ox,oy,14,tp-7,'W',flip=fl)
    if 'crumbs' in fx:
        for n in range(5):
            u=fx['crumbs']-0.3-n*0.15
            if u<0: continue
            cell.dot(ox,oy,7+n%3,int(min(15,tp+6+u*16)),'T' if n%2==0 else 'O')
    if 'cloud' in fx:
        cl=fx['cloud']; cell.dot(ox,oy,5,tp-5,'m',6,2); cell.dot(ox,oy,6,tp-6,'m',3,1)
        for n in range(2): cell.dot(ox,oy,6+n*3,tp-3+int(((cl*5+n*0.5)%1)*3),'B')
    if 0<=fx.get('pebble',-1)<=0.8:
        u=fx['pebble']/0.8; cell.px(x-dir*(0.1+u*0.6)*U,oy+15-4*0.15*u*(1-u)*U,'S')
    if 'howl' in fx:
        for n in range(5):
            f=(fx['howl']*1.5+n*0.2)%1; cell.px(x+dir*(0.2+n*0.04)*U+sin(f*9)*0.5,oy+tp+2-f*6,'c')
    if 'steam' in fx:
        for n in range(3):
            f=(fx['steam']*1.2+n*0.33)%1; cell.px(x+(n-1)*1.6+sin(f*6+n)*0.5,oy+tp-f*6,'A' if f<0.5 else 'a')

def imp(cell,gag,t,face=1):
    flip=face<0; body='imp'; sink=0; hop=0; dance=0; pick=None; fx={}
    if gag=='JONGLIEREN':
        u=(t%0.9)/0.9; spin=['pick_up','pick_mid','pick_down','pick_mid#rotR'][int(t*12)&3]
        pick=((-1 if flip else 1)*sin(u*PI)*2,-4*10*u*(1-u),spin)
        if u<0.12 or u>0.9: sink=1
    elif gag=='SELBSTTREFFER':
        if t<0.35: pick=(0,0,'pick_up')
        elif t<0.45: pick=(3 if flip else -3,-5,'pick_down#rotL')
        else: sink=2 if t<0.6 else 1; fx['dazed']=1; dance=sin(t*9)
    elif gag=='NICKERCHEN':
        if t<2.4: body='imp#'+('rotL' if flip else 'rotR'); sink=3; fx['zz']=1; pick=(-6 if flip else 6,2,'pick_mid#rotR')
        elif t<3.0: hop=3
    elif gag=='VERSTECKEN':
        sink=2; dance=0.5 if int(t*26)%2 else -0.5; pick=(-2 if flip else 2,-1,'pick_up')
    elif gag=='NAGEN':
        pick=(3 if flip else -3,-3+(1 if sin(t*40)>0 else 0),'pick_mid')
    elif gag=='JUBEL': hop=abs(sin(t*PI*3.6))*3
    X=9; FEET=CH-4; cell.shadow(X+8,FEET)
    ox=X+round(dance); oy=FEET-15-round(hop)+sink
    cell.blit(body,ox,oy,flip)
    if fx.get('dazed'): stars(cell,X+8,oy+3,t,3)
    if fx.get('zz'): snore(cell,X+8,oy+8,t)
    if pick: cell.blit(pick[2],ox+round(pick[0]),oy+round(pick[1]),flip)
    else: cell.blit('pick_mid',ox,oy,flip)

def hero(cell,base,gag,t,face=-1,stinkx=None):
    flip=face<0; dir=-1 if flip else 1; frame=base; hop=0; gdy=0; gdx=0; comb=-1; shine=0; dust=-1; nose=False; shiver=False
    if gag=='KAEMMEN':
        comb=t
        if 1.0<=t<=1.4: shine=1
    elif gag=='POSE':
        if t<0.3: hop=sin(t/0.3*PI)*2
        if 0.3<=t<=0.8: shine=2
    elif gag=='STOLPERN':
        if t<0.15: gdx=dir
        elif t<0.6: frame=base+('#rotL' if flip else '#rotR'); gdy=3; gdx=2*dir; dust=t-0.15
        elif t<0.8: hop=2
        else: flip=int(t*8)%2==1
    elif gag=='SCHLOTTERN': shiver=True; gdx=int(t*26)%2
    elif gag=='NASE': nose=True; gdx=1
    X=9; FEET=CH-4; cell.shadow(X+8,FEET)
    ox=X+round(gdx); oy=FEET-15-round(hop)+gdy
    cell.blit(frame,ox,oy,flip); tp=top(base)
    if comb>=0:
        cx=5+int((sin(comb*9)+1)*2.5); cell.dot(ox,oy,cx,tp-1,'k',4,2,flip); cell.dot(ox,oy,cx,tp-1,'T',4,1,flip)
    if shine:
        bx=ox+(4 if flip else 11); by=oy+tp+2
        cell.px(bx,by,'W'); [cell.px(bx+a,by+b,'U') for a,b in ((-1,0),(1,0),(0,-1),(0,1))]
        if shine==2: [cell.px(bx+a,by+b,'W') for a,b in ((-2,0),(2,0),(0,-2),(0,2))]
    if dust>=0:
        d=dust*0.6
        for n in range(4): cell.px(X+8+(n-1.5)*(0.08+d*0.4)*U,FEET-d*2.4-(n&1),'M' if n%2==0 else 'L')
    if nose:
        for n in range(4):
            a=t*4+n*1.6; cell.px(X+8+cos(a)*4,oy+tp+3+sin(a)*1.6,'Z' if n%2==0 else 'q')
        cell.dot(ox,oy,10,tp+4,'n',2,1,flip)
    if shiver:
        f=(t*1.6)%1; cell.dot(ox,oy,12,tp+1+int(f*4),'j',flip=flip)

try: FONT=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',13)
except Exception: FONT=ImageFont.load_default()

def sheet(path,items,cols,fps=15,length=3.4,pause=0.6):
    rows=(len(items)+cols-1)//cols; LH=20
    W=cols*CW*S; H=rows*(CH*S+LH)
    frames=[]
    n=int(length*fps)
    for f in range(n):
        img=Image.new('RGB',(W,H),(36,26,34)); dr=ImageDraw.Draw(img)
        for i,(label,fn,L) in enumerate(items):
            r,c=divmod(i,cols)
            cell=Cell(img,c*CW,0); cell.cy=(r*(CH*S+LH))//S  # Zellenursprung in Kunstpixeln
            # Ursprung genau setzen (Zeilenhöhe ist kein Vielfaches von S)
            sub=Image.new('RGB',(CW*S,CH*S),(36,26,34) if (r+c)%2==0 else (42,30,40))
            sc=Cell(sub,0,0)
            tt=(f/fps)%(L+pause)
            fn(sc,min(tt,L) if tt<L else 0.0, tt<L)
            img.paste(sub,(c*CW*S,r*(CH*S+LH)))
            tw=dr.textlength(label,font=FONT)
            dr.text((c*CW*S+(CW*S-tw)/2,r*(CH*S+LH)+CH*S+2),label,fill=(232,220,194),font=FONT)
        frames.append(img.convert('P',palette=Image.ADAPTIVE,colors=128))
    frames[0].save(path,save_all=True,append_images=frames[1:],duration=int(1000/fps),loop=0,optimize=True)
    print(path,len(frames))

def C(base,gag,L,bony=False): return (lambda cell,t,on: creature(cell,base,gag if on else None,t,bony))
def I(gag,L): return (lambda cell,t,on: imp(cell,gag if on else None,t))
def Hh(base,gag): return (lambda cell,t,on: hero(cell,base,gag if on else None,t))
def loop(fn): return lambda cell,t,on: fn(cell,t,True)
OUT=ROOT+'/docs/gags/'
# 1. Atmen alt/neu (wie im Reddit-Post)
sheet(OUT+'atmen.gif',[('vorher',lambda c,t,on:creature(c,'rotzahn','ATMEN_ALT',t+0.0),5),('nachher',lambda c,t,on:creature(c,'rotzahn','ATMEN_NEU',t),5)],2,length=5,pause=0)
# 2. Skelett
sheet(OUT+'skelett.gif',[('Kopfwurf',C('skelett','KOPFWURF',1.6,True),1.6),('Kopf verloren',C('skelett','KOPFLOS',2.6,True),2.6),('Dribbeln',C('skelett','DRIBBELN',3.0,True),3.0),
    ('Jubel',C('skelett','JUBEL',2.0,True),2.0),('Zähneklappern',C('skelett','ZITTERN',2.0,True),2.0),('Krümel',C('skelett','KRUEMEL',2.2,True),2.2)],3,length=3.6)
# 3. Kreaturen
sheet(OUT+'kreaturen.gif',[(l,C('rotzahn',g,L),L) for l,g,L in [('Pirouette','PIROUETTE',0.9),('Hinfallen','HINFALLEN',1.8),('Tanz','TANZ',1.2),('Einschlafen','EINSCHLAFEN',3.2),('Niesen','NIESEN',1.3),('Furz','FURZ',1.6)]],3,length=3.8)
# 4. Lage
sheet(OUT+'lage.gif',[(l,C(b,g,L),L) for l,b,g,L in [('Sieg: Jubel','rotzahn','JUBEL',2.4),('Welle naht','moos','ZITTERN',2.4),('Hunger','rotzahn','MAGEN',2.0),('Schlechte Laune','schlacke','SCHMOLLEN',2.0),('Blutmond','rotzahn','HEULEN',1.8),('Höllenhitze','moos','SCHWITZEN',1.8)]],3,length=3.0)
# 5. Wichtel
sheet(OUT+'wichtel.gif',[(l,I(g,L),L) for l,g,L in [('Jonglieren','JONGLIEREN',1.8),('Selbsttreffer','SELBSTTREFFER',1.6),('Nickerchen','NICKERCHEN',3.0),('Verstecken','VERSTECKEN',2.4),('Hunger','NAGEN',1.6),('Jubel','JUBEL',2.0)]],3,length=3.6)
# 6. Helden
def stinky(cell,t,on):
    # Kreatur lässt eine fahren, der Held daneben hält sich die Nase zu
    big=Cell(cell.img,0,0)
    tt=t%1.6
    creature(Cell(cell.img,-7,0),'rotzahn','FURZ',tt)
    hero(Cell(cell.img,9,0),'knappe','NASE' if tt>0.35 else None,t)
sheet(OUT+'helden.gif',[(l,Hh('knappe',g),L) for l,g,L in [('Haare kämmen','KAEMMEN',1.6),('Posieren','POSE',1.0),('Stolpern','STOLPERN',1.2),('Schlottern','SCHLOTTERN',2.0)]]+[('Mief',stinky,1.6)],3,length=3.0)
