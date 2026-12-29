import re,zlib,json
CL=dict(re.findall(r'club\("(\w+)", "([^"]+)"',open('Board.kt',encoding='utf-8').read()))
ST=[n for b in re.findall(r'" to listOf\((.*?)\)',open('Star.kt',encoding='utf-8').read()) for n in re.findall(r'"([^"]+)"',b)]
assert len(ST)==76
KI={};SK={};parts=[]
for l in open('mondatok.txt',encoding='utf-8'):
    l=l.strip()
    if not l or l[0]=='#': continue
    if l[0]=='@' and '=' in l: a,b=l[1:].split('=');(SK.__setitem__(a[1:],b) if a[0]=='!' else KI.__setitem__(a,b));continue
    parts+= [p.strip() for p in l.split(': ',1)[1].split(' / ')]
art=lambda w:('az ' if w[0].lower() in 'aáeéiíoóöőuúüű' or w=='MTK' else 'a ')
ONES=['','egy','kettő','három','négy','öt','hat','hét','nyolc','kilenc'];T1=['','tizen','huszon','harminc','negyven','ötven','hatvan','hetven','nyolcvan','kilencven'];T0=['','tíz','húsz']+T1[3:]
def num(n):
    h=('' if n<100 else 'száz' if n<200 else ONES[n//100]+'száz'); n%=100
    s=h+(T0[n//10] if n%10==0 else T1[n//10]+ONES[n%10])
    return s[:-5]+'két' if s.endswith('kettő') else s
SC=['nulla','egy','kettő','három','négy','öt']
AM=sorted({t*k*f for t in(1,2,3,4,6,12) for k in(1,2,4,8) for f in(1,2)}|{5,10,15,20,25,30,40,50,60,70,80,90,100,110,120,130,140,150,36,72,144,288,18})
JEGY=[2, 4, 6, 8, 10, 12, 16, 18, 20, 22, 24, 26, 28, 30, 32, 33, 34, 36, 38, 39, 40, 42, 44, 45, 46, 48, 50, 51, 52, 54, 56, 57, 58, 60, 62, 63, 64, 66, 68, 69, 70, 72, 74, 75, 76, 78, 80, 81, 82, 84, 86, 87, 88, 90, 92, 93, 94, 96, 98, 99, 100, 102, 104, 105, 106, 108, 110, 111, 112, 114, 116, 117, 118, 120, 122, 123, 124, 126, 128, 129, 130, 132, 134, 135, 136, 138, 140, 141, 142, 144, 146, 147, 148, 150, 152, 153, 154, 156, 158, 159, 160, 162, 164, 165, 166, 168, 171, 172, 174, 176, 177, 178, 180, 182, 183, 184, 186, 188, 189, 190, 192, 194, 195, 196, 198, 200, 201, 202, 204, 206, 207, 208, 210, 212, 213, 214, 216, 218, 219, 220, 222, 224, 225, 228, 231, 232, 234, 236, 237, 240, 242, 243, 244, 246, 248, 249, 250, 252, 254, 256, 258, 260, 261, 264, 266, 267, 268, 270, 272, 273, 276, 279, 280, 282, 284, 285, 288, 290, 291, 292, 294, 296, 297, 298, 300, 302, 303, 306, 308, 309, 312, 316, 318, 320, 321, 324, 327, 328, 330, 332, 333, 336, 338, 342, 344, 346, 348, 352, 354, 356, 360, 362, 363, 364, 366, 368, 369, 370, 372, 375, 376, 378, 380, 381, 384, 387, 388, 390, 396, 399, 400, 402, 404, 405, 408, 410, 412, 414, 416, 418, 420, 426, 428, 432, 435, 436, 438, 440, 444, 447, 448, 450, 452, 453, 458, 459, 462, 464, 466, 474, 480, 484, 486, 492, 496, 498, 500, 506, 507, 508, 512, 514, 516, 519, 522, 528, 532, 534, 540, 543, 544, 546, 552, 555, 558, 564, 568, 570, 572, 576, 578, 580, 582, 584, 586, 592, 594, 596, 600, 604, 606, 612, 615, 616, 618, 624, 627, 642, 648, 654, 660, 664, 666, 672, 676, 678, 687, 688, 692, 696, 699, 712, 724, 726, 736, 738, 740, 744, 750, 759, 762, 768, 771, 774, 798, 808, 810, 816, 820, 832, 836, 852, 858, 867, 870, 876, 879, 888, 894, 904, 906, 916, 918, 924, 928, 932, 996, 1000, 1012, 1014, 1024, 1028, 1032, 1038, 1068, 1086, 1104, 1110, 1144, 1156, 1168, 1172, 1212, 1230, 1248, 1254, 1356, 1374, 1392, 1398, 1500, 1518, 1536, 1542, 1716, 1734, 1752, 1758] # fél millióban
out={}
def add(d,s): out[format(zlib.crc32(d.encode()),'08x')]=(d,s)
for p in dict.fromkeys(parts):
    if p[0]=='@': continue
    m=re.findall(r'\{(\w+)\}',p); assert len(m)<=1,p
    if not m: add(p,p);continue
    v=m[0];tag='{%s}'%v
    if v in 'no': L=[(x,x) for x in('Zsolt','Niki','Máté','Réka')]
    elif v=='k': L=[(CL[c],KI[c]) for c in CL]
    elif v in('ak','ak2'): L=[(art(CL[c])+CL[c],art(CL[c])+KI[c]) for c in CL]
    elif v=='m': L=[(str(a//2)+(',5' if a%2 else ''),(num(a//2)+' és fél' if a%2 else num(a//2))) for a in (JEGY if p.startswith('Az ára') else [2*x for x in AM])]
    elif v=='j': L=[(x,SK.get(x,x)) for x in ST]
    elif v=='g': L=[(x,x) for x in('piros','zöld','kék','lila','sárga','arany')]
    elif v=='s': L=[(SC[a]+' '+SC[b],)*2 for a in range(5) for b in range(5) if a+b<=6]
    for d,s in L: add(p.replace(tag,d),p.replace(tag,s))
assert set(CL)==set(KI),set(CL)^set(KI)
if __name__=='__main__': print(len(out),sum(len(d) for d,_ in out.values()))
