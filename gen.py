import re,zlib,json
CL=dict(re.findall(r'club\("(\w+)", "([^"]+)"',open('Board.kt',encoding='utf-8').read()))
ST=[n for b in re.findall(r'" to listOf\((.*?)\)',open('Star.kt',encoding='utf-8').read()) for n in re.findall(r'"([^"]+)"',b)]
assert len(ST)==100
KI={};SK={};parts=[]
for l in open('mondatok.txt',encoding='utf-8'):
    l=l.strip()
    if not l or l[0]=='#': continue
    if l[0]=='@' and '=' in l: a,b=l[1:].split('=');(SK.__setitem__(a[1:],b) if a[0]=='!' else KI.__setitem__(a,b));continue
    parts+= [p.strip() for p in l.split(': ',1)[1].split(' / ')]
art=lambda w:('az ' if w[0].lower() in 'aáeéiíoóöőuúüű' or w=='MTK' or w[:3] in('RB ','Erb') else 'a ')
ONES=['','egy','kettő','három','négy','öt','hat','hét','nyolc','kilenc'];T1=['','tizen','huszon','harminc','negyven','ötven','hatvan','hetven','nyolcvan','kilencven'];T0=['','tíz','húsz']+T1[3:]
def num(n):
    if n>=1000: return 'ezer'+('' if n==1000 else num(n-1000))
    h=('' if n<100 else 'száz' if n<200 else ONES[n//100]+'száz'); n%=100
    s=h+(T0[n//10] if n%10==0 else T1[n//10]+ONES[n%10])
    return s[:-5]+'két' if s.endswith('kettő') else s
SC=['nulla','egy','kettő','három','négy','öt']
AM=sorted({t*k*f for t in(1,2,3,4,6,12) for k in(1,2,4,8) for f in(1,2)}|{5,10,15,20,25,30,40,50,60,70,80,90,100,110,120,130,140,150,36,72,144,288,18}|{10*k for k in range(1,31)})
JEGY=[1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 12, 13, 14, 15, 16, 18, 20, 21, 22, 24, 26, 27, 28, 30, 31, 32, 34, 36, 38, 40, 42, 44, 45, 48, 50, 52, 54, 56, 58, 60, 62, 63, 64, 68, 72, 76, 80, 81, 84, 86, 88, 90, 96, 98, 100, 104, 108, 112, 116, 120, 124, 126, 128, 130, 136, 144, 152, 160, 162, 168, 172, 176, 180, 192, 194, 196, 200, 216, 232, 240, 252, 256, 260, 288, 304, 324, 336, 344, 360, 384, 388, 392, 400, 432, 464, 480, 504, 520, 576, 608, 648, 688, 720, 776, 864] # fél millióban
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
