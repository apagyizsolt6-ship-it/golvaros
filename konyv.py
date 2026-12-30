import wave,re,os,sys,difflib
import numpy as np
from piper import PiperVoice, SynthesisConfig
from faster_whisper import WhisperModel
SH,N=int(sys.argv[1]),int(sys.argv[2])
KI={'Real Madrid':'Reál Madrid','Yamal':'Jamál','Liverpool':'Liverpúl','Starton':'Sztarton','Start ':'Sztart ','VIP':'vip','Imre':'Imre'}
def say(t):
    for a,b in KI.items(): t=t.replace(a,b)
    return t
S=[l.rstrip('\n') for l in open('konyv.txt',encoding='utf-8') if l.strip() and l[0]!='#']
OLD={}
if os.path.exists('konyv_log.txt'):
    for l in open('konyv_log.txt',encoding='utf-8'): q=l.rstrip('\n').split('|'); OLD[q[1]]=(float(q[0]))
todo=[(i,t) for i,t in enumerate(S) if OLD.get(t,0)<.9]
v=PiperVoice.load('hu_HU-imre-medium.onnx'); m=WhisperModel('medium',compute_type='int8',cpu_threads=4)
def rd(p):
    w=wave.open(p); return np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float32)/32768,w.getframerate()
def load(p):
    a,s=rd(p); n=int(len(a)*16000/s); return np.interp(np.linspace(0,len(a)-1,n),np.arange(len(a)),a).astype(np.float32)
norm=lambda t:re.sub(r'(.)\1+',r'\1',re.sub(r'[^\w]','',t.lower()))
SET=[(1.12,.4,.5),(1.05,.5,.6),(1.2,.3,.4),(1.1,.667,.8),(1.15,.2,.3),(1.25,.5,.5),(1.0,.4,.4),(1.18,.6,.7)]
os.makedirs('kk',exist_ok=True); log=[]
import zlib
for k,(i,t) in enumerate(todo):
    if k%N!=SH: continue
    best=None; h=format(zlib.crc32(t.encode()),'08x')
    for j,(a,b,c) in enumerate(SET):
        p=f't{j}.wav'
        with wave.open(p,'wb') as f: v.synthesize_wav(say(t),f,syn_config=SynthesisConfig(length_scale=a,noise_scale=b,noise_w_scale=c))
        x=' '.join(q.text.strip() for q in m.transcribe(load(p),language='hu',beam_size=3)[0])
        r=max(difflib.SequenceMatcher(None,norm(u),norm(x)).ratio() for u in(t,say(t)))
        if best is None or r>best[0]: best=(r,rd(p),x)
        if r>=.975: break
    a,sr=best[1]; e=np.where(np.abs(a)>.012)[0]; a=a[max(0,e[0]-600):e[-1]+1500]
    q=np.sqrt(np.mean(a[np.abs(a)>.02]**2)); a=np.clip(a/q*.13,-.97,.97)
    with wave.open(f'kk/{h}.wav','wb') as f: f.setnchannels(1);f.setsampwidth(2);f.setframerate(sr);f.writeframes((a*32767).astype(np.int16).tobytes())
    log.append(f'{best[0]:.2f}|{t}|{best[2]}'); print(log[-1],flush=True)
open(f'kk/log_{SH}.txt','w',encoding='utf-8').write('\n'.join(log)+('\n' if log else ''))
