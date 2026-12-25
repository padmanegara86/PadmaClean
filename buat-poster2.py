from PIL import Image, ImageDraw, ImageFont, ImageFilter
import os
W,H=1080,1920
POP="/home/hatch/workspace/custom-skills/anidoodle/engine/assets/fonts/Poppins-Bold.ttf"
MON="/home/hatch/workspace/custom-skills/video-animasi-ringan/fonts/Montserrat-Bold.ttf"
MONX="/home/hatch/workspace/custom-skills/video-animasi-ringan/fonts/Montserrat-ExtraBold.ttf"
NOTO="/usr/share/fonts/truetype/noto/NotoSans-Regular.ttf"
NOTOB="/usr/share/fonts/truetype/noto/NotoSans-Bold.ttf"
def font(p,s): return ImageFont.truetype(p,s)
def center(d,y,text,f,fill=(255,255,255),spacing=0):
    if spacing:
        ws=[d.textlength(c,font=f) for c in text]; total=sum(ws)+spacing*(len(text)-1); x=(W-total)/2
        for c,w in zip(text,ws): d.text((x,y),c,font=f,fill=fill); x+=w+spacing
        return
    d.text(((W-d.textlength(text,font=f))/2,y),text,font=f,fill=fill)

img=Image.new("RGB",(W,H)); px=img.load()
for y in range(H):
    t=y/H
    for x in range(W):
        s=x/W
        px[x,y]=(int(2+16*s+8*t),int(10+34*s+30*t),int(42+55*s+85*t))
img=img.convert("RGBA")
glow=Image.new("RGBA",(W,H),(0,0,0,0)); gd=ImageDraw.Draw(glow)
gd.ellipse((-400,-450,600,550),fill=(0,150,255,95))
gd.ellipse((550,1200,1500,2100),fill=(0,90,255,85))
gd.ellipse((650,-300,1300,350),fill=(90,210,255,60))
img.alpha_composite(glow.filter(ImageFilter.GaussianBlur(120)))
d=ImageDraw.Draw(img)
for r,a in [(470,60),(545,36),(625,22)]:
    d.ellipse((540-r,900-r,540+r,900+r),outline=(120,200,255,a),width=3)
for x,y,s in [(105,360,17),(970,320,21),(935,690,13),(120,760,12),(985,1180,16),(80,1260,14),(150,170,12),(940,150,12)]:
    d.polygon([(x,y-s),(x+s//4,y-s//4),(x+s,y),(x+s//4,y+s//4),(x,y+s),(x-s//4,y+s//4),(x-s,y),(x-s//4,y-s//4)],fill=(175,228,255,230))

icon=Image.open("/home/hatch/workspace/padmaclean-apk/project/app/src/main/res/mipmap-xxxhdpi/ic_launcher.png").convert("RGBA").resize((132,132),Image.LANCZOS)
mask=Image.new("L",(132,132),0); ImageDraw.Draw(mask).rounded_rectangle((0,0,132,132),32,fill=255)
img.paste(icon,((W-132)//2,46),mask); d=ImageDraw.Draw(img)
center(d,192,"PADMANEGARA STUDIO",font(MON,28),(165,215,255),spacing=6)
center(d,232,"HP PENUH, JADI LEMOT?",font(MONX,72))
center(d,328,"PadmaClean",font(POP,96),(120,205,255))
center(d,442,"Bersihkan sampah. Legakan RAM.",font(NOTO,42),(228,242,255))

def phone(path,crop,w,angle):
    shot=Image.open(path).convert("RGB")
    shot=shot.crop((0,int(shot.height*crop[0]),shot.width,int(shot.height*crop[1])))
    h=int(w*shot.height/shot.width); shot=shot.resize((w,h),Image.LANCZOS)
    card=Image.new("RGBA",(w+24,h+24),(0,0,0,0)); cd=ImageDraw.Draw(card)
    cd.rounded_rectangle((2,2,w+22,h+22),48,fill=(15,22,36,255),outline=(155,208,255,255),width=3)
    m=Image.new("L",(w,h),0); ImageDraw.Draw(m).rounded_rectangle((0,0,w,h),40,fill=255)
    card.paste(shot,(12,12),m)
    return card.rotate(angle,expand=True,resample=Image.BICUBIC)

def paste_center(base,card,cx,cy):
    shadow=Image.new("RGBA",(W,H),(0,0,0,0))
    sh=Image.new("RGBA",card.size,(0,0,0,170)); sh.putalpha(card.split()[3])
    shadow.alpha_composite(sh,(cx-card.width//2,cy-card.height//2+22))
    base.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(24)))
    base.alpha_composite(card,(cx-card.width//2,cy-card.height//2))

left=phone("/home/hatch/workspace/user/files/61064_0_1prw.jpg",(0.19,0.66),390,7)
right=phone("/home/hatch/workspace/user/files/61098_0_mzx6.jpg",(0.50,0.90),390,-7)
centerp=phone("/home/hatch/workspace/user/files/61063_1_vsgj.jpg",(0.045,0.465),500,0)
paste_center(img,left,245,880)
paste_center(img,right,835,880)
paste_center(img,centerp,540,845)
d=ImageDraw.Draw(img)
# badges on phones
for x,y,t,c in [(245,1155,"PERFORMA",(124,92,255)),(835,1155,"TEMA TERANG",(0,150,255)),(540,1155,"PINDAI & BERSIHKAN",(0,190,110))]:
    f=font(MON,27); w=int(d.textlength(t,font=f))+52
    d.rounded_rectangle((x-w//2,y,x+w//2,y+56),28,fill=c+(255,))
    bb=d.textbbox((0,0),t,font=f)
    d.text((x-(bb[2]-bb[0])/2-bb[0],y+(56-(bb[3]-bb[1]))/2-bb[1]),t,font=f,fill=(255,255,255))

features=[
 ("Hapus sampah","Cache & sisa aplikasi\nterhapus bersih",(0,170,255)),
 ("Legakan RAM","Aplikasi latar\ndihentikan",(124,92,255)),
 ("Turunkan suhu","Aplikasi terberat\ndihentikan",(255,80,80)),
 ("Hemat baterai","Aplikasi latar\ndibatasi",(0,190,110)),
 ("Shizuku & Root","Lebih maksimal, tanpa\nroot tetap bisa",(255,150,0)),
 ("Tanpa iklan","Tidak perlu\ninternet",(0,190,200)),
]
y=1245; cw,ch,gap=472,128,24; x0=(W-cw*2-gap)//2
for i,(t,sub,c) in enumerate(features):
    x=x0+(i%2)*(cw+gap); yy=y+(i//2)*(ch+18)
    d.rounded_rectangle((x,yy,x+cw,yy+ch),28,fill=(7,34,78,255),outline=(120,195,255,170),width=2)
    d.rounded_rectangle((x+22,yy+24,x+92,yy+94),20,fill=c+(255,))
    cx,cy=x+57,yy+59
    d.line([(cx-14,cy),(cx-3,cy+12),(cx+17,cy-15)],fill=(255,255,255),width=7)
    d.text((x+116,yy+18),t,font=font(NOTOB,36),fill=(255,255,255))
    d.multiline_text((x+116,yy+62),sub,font=font(NOTO,25),fill=(185,218,248),spacing=4)

y=1245+3*(ch+18)+14
d.rounded_rectangle((275,y,805,y+92),46,fill=(0,190,110,255))
_f=font(MONX,44); _bb=d.textbbox((0,0),"COBA PADMACLEAN",font=_f)
d.text(((W-(_bb[2]-_bb[0]))/2-_bb[0],y+(92-(_bb[3]-_bb[1]))/2-_bb[1]),"COBA PADMACLEAN",font=_f,fill=(255,255,255))
center(d,y+116,"@padmanegara.go.id  •  padmanegara.my.id",font(NOTO,34),(190,225,255))
out="/home/hatch/workspace/your_files/PadmaClean-Poster-9x16.png"
img.convert("RGB").save(out,optimize=True)
print(out,img.size,os.path.getsize(out))
