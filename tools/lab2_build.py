import sys, math, random; sys.path.insert(0,'/home/claude/proj/tools')
from glbkit import *
from PIL import Image, ImageDraw
A='/home/claude/proj/app/src/main/assets/'
K='/home/claude/proj/app/src/main/java/com/bohdan/horror/'
CELL=3.0; H=3.2; GW=29; GH=24
floor=set()
def rect(c0,r0,c1,r1):
    for c in range(c0,c1+1):
        for r in range(r0,r1+1): floor.add((c,r))
def hl(r,c0,c1): rect(c0,r,c1,r)
def vl(c,r0,r1): rect(c,r0,c,r1)
rect(1,1,4,4)
for r in (2,5,8,11,14,17,20): hl(r,5,21)
vl(21,2,5); vl(5,5,8); vl(21,8,11); vl(5,11,14); vl(21,14,17); vl(5,17,20)
rect(22,18,26,22)
walls=set()
for (c,r) in floor:
    for dx in (-1,0,1):
        for dy in (-1,0,1):
            n=(c+dx,r+dy)
            if n not in floor and 0<=n[0]<GW and 0<=n[1]<GH: walls.add(n)
def runs(cells):
    out=[]
    for r in range(GH):
        c=0
        while c<GW:
            if (c,r) in cells:
                c0=c
                while c<GW and (c,r) in cells: c+=1
                out.append((c0,c,r))
            else: c+=1
    return out
lab=N('Lab2')
for c0,c1,r in runs(floor):
    lab.box(((c1-c0)*CELL,0.2,CELL),((c0+c1)/2*CELL,-0.1,(r+0.5)*CELL),(0.16,0.17,0.16))
    lab.box(((c1-c0)*CELL,0.2,CELL),((c0+c1)/2*CELL,H+0.1,(r+0.5)*CELL),(0.2,0.2,0.2))
SOL=[]
for c0,c1,r in runs(walls):
    lab.box(((c1-c0)*CELL,H+0.4,CELL),((c0+c1)/2*CELL,H/2+0.1,(r+0.5)*CELL),(0.27,0.31,0.27))
    SOL.append((c0*CELL,r*CELL,c1*CELL,(r+1)*CELL))
rc=[(2,2),(21,2),(21,5),(5,5),(5,8),(21,8),(21,11),(5,11),(5,14),(21,14),(21,17),(5,17),(5,20),(21,20),(24,20)]
route=[((a+0.5)*CELL,(b+0.5)*CELL) for a,b in rc]
lamps=[]
for i in range(1,len(route)):
    a=route[i-1]; b=route[i]; n=max(1,int(math.hypot(b[0]-a[0],b[1]-a[1])//6))
    lab.box((0.15,0.15,abs(b[1]-a[1])+0.3) if abs(b[0]-a[0])<0.1 else (abs(b[0]-a[0])+0.3,0.15,0.15),((a[0]+b[0])/2,3.0,(a[1]+b[1])/2),(0.4,0.4,0.42))
    for k in range(n):
        t=(k+0.5)/n; lamps.append((a[0]+(b[0]-a[0])*t,a[1]+(b[1]-a[1])*t))
for p in [(9,9),(70,61.5),(76,56),(76,67)]: lamps.append(p)
for lx,lz in lamps: lab.box((0.6,0.08,0.3),(lx,H-0.04,lz),(1.0,0.9,0.8),emis=(0.9,0.8,0.7))
# бочка з червоною кислотою
bar=lab.node('barrel',(9,0,6))
bar.cyl(0.9,1.3,(0,0.65,0),(0.28,0.28,0.30),n=20); bar.cyl(0.82,0.06,(0,1.28,0),(0.9,0.06,0.06),emis=(0.9,0.08,0.08),n=20)
for i in range(3): bar.cyl(0.92,0.08,(0,0.25+i*0.4,0),(0.85,0.7,0.1),n=20)
for (tx,tz) in [(4.5,4.5),(4.5,13.5),(13.5,13.5)]:
    lab.cyl(0.7,2.2,(tx,1.1,tz),(0.3,0.33,0.3),n=16); lab.cyl(0.72,0.1,(tx,1.5,tz),(0.8,0.1,0.1),emis=(0.4,0.0,0.0),n=16)
# двері з кодом
pd=lab.node('pdoor'); pd.box((0.4,2.8,3.0),(22.5,1.4,7.5),(0.35,0.38,0.40)); pd.box((0.45,0.2,3.0),(22.5,2.7,7.5),(0.8,0.1,0.1),emis=(0.5,0.0,0.0))
lab.box((0.1,0.5,0.35),(21.3,1.3,6.1),(0.08,0.08,0.09))
for i in range(4): lab.box((0.03,0.06,0.06),(21.24,1.2+i*0.07,6.1),(0.1,0.9,0.2),emis=(0.1,0.7,0.15))
cd=lab.node('cdoor'); cd.box((0.4,2.8,3.0),(64.5,1.4,61.5),(0.35,0.38,0.40)); cd.box((0.45,0.2,3.0),(64.5,2.7,61.5),(0.1,0.3,0.8),emis=(0.0,0.1,0.5))
# комп'ютер і динаміт
lab.box((1.2,0.8,2.0),(80.2,0.4,61.5),(0.2,0.2,0.22)); lab.box((0.1,0.7,1.0),(80.7,1.25,61.5),(0.1,0.9,0.2),emis=(0.1,0.9,0.2)); lab.box((0.5,0.05,0.9),(79.9,0.85,61.5),(0.15,0.15,0.16))
DY=[(69,55.5),(69,67.5),(79.5,56.0),(79.5,67.0)]
dn=lab.node('dyna')
for (dx_,dz_) in DY:
    for i in range(6):
        ang=i*math.pi/3; dn.cyl(0.06,0.5,(dx_+0.12*math.cos(ang),0.25,dz_+0.12*math.sin(ang)),(0.75,0.08,0.08))
    dn.box((0.4,0.06,0.4),(dx_,0.3,dz_),(0.05,0.05,0.05)); dn.box((0.12,0.04,0.1),(dx_,0.55,dz_),(0.1,0.9,0.2),emis=(0.1,0.7,0.15))
SOL.append((8.1,5.1,9.9,6.9)); SOL.append((79.6,60.5,80.8,62.5))
write_glb(lab,A+'lab2.glb')
kt='package com.bohdan.horror\n\nobject Lab2Data {\n    const val PDOOR_X = 22.5f\n    const val PDOOR_Z = 7.5f\n    const val CDOOR_X = 64.5f\n    const val CDOOR_Z = 61.5f\n    const val COMP_X = 80.0f\n    const val COMP_Z = 61.5f\n    val dyna = arrayOf(\n%s\n    )\n    val route = arrayOf(\n%s\n    )\n    val lamps = arrayOf(\n%s\n    )\n    val solids = arrayOf(\n%s\n    )\n}\n'%(',\n'.join('        floatArrayOf(%.1ff, %.1ff)'%p for p in DY),',\n'.join('        floatArrayOf(%.2ff, %.2ff)'%p for p in route),',\n'.join('        floatArrayOf(%.2ff, %.2ff)'%p for p in lamps),',\n'.join('        floatArrayOf(%.1ff, %.1ff, %.1ff, %.1ff)'%s for s in SOL))
open(K+'Lab2Data.kt','w').write(kt)
# ---- велосипед (вперед +Z)
bk=N('Bike')
for z in (0.55,-0.55):
    bk.cyl(0.33,0.05,(0,0.33,z),(0.05,0.05,0.05),rot=(0,0,90),n=18); bk.cyl(0.25,0.06,(0,0.33,z),(0.5,0.5,0.55),rot=(0,0,90),n=18)
bk.box((0.04,0.04,1.1),(0,0.68,0.0),(0.8,0.1,0.1)); bk.box((0.04,0.5,0.04),(0,0.5,-0.35),(0.8,0.1,0.1)); bk.box((0.04,0.04,0.7),(0,0.45,0.1),(0.8,0.1,0.1))
bk.box((0.04,0.6,0.04),(0,0.7,0.52),(0.15,0.15,0.16)); bk.box((0.62,0.035,0.035),(0,1.0,0.52),(0.1,0.1,0.1)); bk.box((0.12,0.05,0.28),(0,0.95,-0.4),(0.05,0.05,0.05))
bk.box((0.06,0.06,0.06),(0,0.25,0.0),(0.4,0.4,0.42)); bk.box((0.04,0.04,0.3),(0.12,0.1,0.0),(0.3,0.3,0.3))
write_glb(bk,A+'bike.glb')
# ---- портрет гравця
im=Image.new('RGB',(256,256),(12,12,18)); d=ImageDraw.Draw(im)
d.ellipse((78,50,178,170),fill=(60,60,70)); d.ellipse((20,150,236,330),fill=(45,45,55)); d.text((118,90),'?',fill=(200,200,210))
im.save(A+'portrait_player.png')
import os
print(len(floor),'клітин',len(SOL),'стін',len(lamps),'ламп', round(sum(math.hypot(route[i][0]-route[i-1][0],route[i][1]-route[i-1][1]) for i in range(1,len(route)))),'м маршрут',os.path.getsize(A+'lab2.glb')//1024,'KB')
