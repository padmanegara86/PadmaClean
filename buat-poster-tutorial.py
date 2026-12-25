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
def ctext(d,cx,cy,text,f,fill=(255,255,255)):
    bb=d.textbbox((0,0),text,font=f)
    d.text((cx-(bb[2]-bb[0])/2-bb[0],cy-(bb[3]-bb[1])/2-bb[1]),text,font=f,fill=fill)

img=Image.new("RGB",(W,H)); px=img.load()
for y in range(H):
    t=y/H
    for x in range(W):
        s=x/W; px[x,y]=(int(2+16*s+8*t),int(10+34*s+30*t),int(42+55*s+85*t))
img=img.convert("RGBA")
glow=Image.new("RGBA",(W,H),(0,0,0,0)); gd=ImageDraw.Draw(glow)
gd.ellipse((-400,-450,600,550),fill=(0,150,255,95)); gd.ellipse((550,1250,1500,2150),fill=(0,90,255,85))
img.alpha_composite(glow.filter(ImageFilter.GaussianBlur(120)))
d=ImageDraw.Draw(img)
for x,y,s in [(105,330,16),(970,300,20),(950,900,13),(95,1050,12),(985,1500,15)]:
    d.polygon([(x,y-s),(x+s//4,y-s//4),(x+s,y),(x+s//4,y+s//4),(x,y+s),(x-s//4,y+s//4),(x-s,y),(x-s//4,y-s//4)],fill=(175,228,255,230))

icon=Image.open("/home/hatch/workspace/padmaclean-apk/project/app/src/main/res/mipmap-xxxhdpi/ic_launcher.png").convert("RGBA").resize((132,132),Image.LANCZOS)
mask=Image.new("L",(132,132),0); ImageDraw.Draw(mask).rounded_rectangle((0,0,132,132),32,fill=255)
img.paste(icon,((W-132)//2,44),mask); d=ImageDraw.Draw(img)
center(d,190,"PADMANEGARA STUDIO",font(MON,28),(165,215,255),spacing=6)
center(d,230,"CARA INSTALL",font(MONX,84))
center(d,326,"PadmaClean",font(POP,92),(120,205,255))
center(d,436,"APK di luar Play Store",font(NOTOB,44),(228,242,255))

steps=[
 ("1","Unduh file APK","Ketuk link unduhan PadmaClean.\nTunggu sampai selesai.",(0,170,255)),
 ("2","Buka file APK","Buka folder Unduhan,\nlalu ketuk PadmaClean-v2.0.apk",(124,92,255)),
 ("3","Ketuk Install","Di layar pemasangan,\nketuk tombol Install / Pasang.",(255,150,0)),
 ("4","Izinkan bila diblokir","Pengaturan > Izinkan dari\nsumber ini > kembali.",(255,80,80)),
 ("5","Install lagi, selesai","Ketuk Install sekali lagi.\nBuka PadmaClean, siap dipakai.",(0,190,110)),
]
y=516; x0,cw,ch=64,952,160
for idx,(num,t,sub,c) in enumerate(steps):
    d.rounded_rectangle((x0,y,x0+cw,y+ch),34,fill=(7,34,78,255),outline=(120,195,255,170),width=2)
    d.ellipse((x0+36,y+24,x0+148,y+136),fill=c+(255,))
    ctext(d,x0+92,y+80,num,font(MONX,54))
    d.text((x0+196,y+20),t,font=font(NOTOB,43),fill=(255,255,255))
    d.multiline_text((x0+196,y+76),sub,font=font(NOTO,31),fill=(190,222,250),spacing=5)
    ix,iy=x0+cw-118,y+80
    d.rounded_rectangle((ix-52,iy-52,ix+52,iy+52),26,fill=c+(255,))
    if idx==0:
        d.line([(ix,iy-28),(ix,iy+16)],fill=(255,255,255),width=9)
        d.polygon([(ix-20,iy+2),(ix+20,iy+2),(ix,iy+30)],fill=(255,255,255))
        d.line([(ix-28,iy+34),(ix+28,iy+34)],fill=(255,255,255),width=8)
    elif idx==1:
        d.rounded_rectangle((ix-34,iy-20,ix+34,iy+28),8,outline=(255,255,255),width=8)
        d.line([(ix-34,iy-20),(ix-12,iy-34),(ix+14,iy-34)],fill=(255,255,255),width=8)
    elif idx==2:
        d.rounded_rectangle((ix-38,iy-22,ix+38,iy+22),22,fill=(255,255,255))
        ctext(d,ix,iy,"OK",font(MONX,30),fill=c+(255,))
    elif idx==3:
        d.rounded_rectangle((ix-38,iy-20,ix+38,iy+20),20,fill=(255,255,255))
        d.ellipse((ix+2,iy-15,ix+32,iy+15),fill=c+(255,))
    else:
        d.line([(ix-26,iy+2),(ix-6,iy+24),(ix+30,iy-26)],fill=(255,255,255),width=11)
    y+=ch+18

# warning box
d.rounded_rectangle((x0,y+4,x0+cw,y+342),30,fill=(80,48,0,255),outline=(255,190,60,255),width=2)
d.text((x0+44,y+28),"Peringatan keamanan itu wajar.",font=font(NOTOB,38),fill=(255,225,150))
groups=[
 ["Android biasanya memperingatkan APK dari luar","Play Store. Itu bukan bukti virus."],
 ["Bila Play Protect meminta pindai, ketuk","Pindai aplikasi, tunggu, lalu Install."],
 ["Hanya lanjut dari link resmi kami.","Bila ragu, berhenti dan jangan install."],
]
yy=y+92
for g in groups:
    d.ellipse((x0+46,yy+10,x0+62,yy+26),fill=(255,190,60,255))
    for ln in g:
        d.text((x0+84,yy),ln,font=font(NOTO,31),fill=(255,240,205)); yy+=38
    yy+=8
center(d,1852,"@padmanegara.go.id  •  padmanegara.my.id",font(NOTO,34),(190,225,255))
out="/home/hatch/workspace/your_files/PadmaClean-Tutorial-Install-9x16.png"
img.convert("RGB").save(out,optimize=True)
print(out,img.size,os.path.getsize(out))
