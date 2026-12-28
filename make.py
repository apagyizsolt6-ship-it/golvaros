import subprocess,glob,wave,re,difflib,shutil,os
import numpy as np
from faster_whisper import WhisperModel
REF={'03':'Zsolt megvette! Új klubja: Manchester United','06':'Sípszó! Real Madrid, Juventus. Elindult a labda!','09':'Góól! Real Madrid! Felrobbant a lelátó!','10':'Góól! Juventus! Egyenlített Máté csapata!','14':'Bayern München, Liverpool, Arsenal, Paris Saint-Germain, Borussia Dortmund, Feyenoord, Galatasaray','04':'Máté jegyet vesz, 32 millió. Niki mosolyog.'}
def load(p):
    w=wave.open(p); a=np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float32)/32768
    n=int(len(a)*16000/w.getframerate()); return np.interp(np.linspace(0,len(a)-1,n),np.arange(len(a)),a).astype(np.float32)
norm=lambda t:re.sub(r'[^\w ]','',re.sub(r'(.)\1+',r'\1',t.lower()))
m=WhisperModel('medium',compute_type='int8')
SET=[(1.0,.667,.8),(1.1,.4,.6),(1.1,.2,.3),(1.2,.4,.5),(1.2,.2,.2),(1.3,.3,.3)]
os.makedirs('t',exist_ok=True); out=[]
for l in open('lines.txt',encoding='utf-8'):
    n,r,t=l.rstrip('\n').split('|'); best=None
    for i,(a,b,c) in enumerate(SET):
        p=f't/{n}_{i}.wav'
        subprocess.run(['python','-m','piper','-m','hu_HU-imre-medium','--length-scale',str(a*float(r)),'--noise-scale',str(b),'--noise-w-scale',str(c),'-f',p,'--',t],check=True,stderr=subprocess.DEVNULL)
        x=' '.join(s.text.strip() for s in m.transcribe(load(p),language='hu',beam_size=5)[0])
        q=difflib.SequenceMatcher(None,norm(REF.get(n,t)),norm(x)).ratio()
        out.append(f'{n}|{i}|{q:.2f}|{x}')
        if best is None or q>best[0]: best=(q,p)
    shutil.copy(best[1],f'hang/{n}.wav'); out.append(f'{n}|LEGJOBB|{best[0]:.2f}|{best[1]}')
open('hang/atirat.txt','w',encoding='utf-8').write('\n'.join(out)+'\n')
