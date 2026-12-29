import wave,re,os,sys,difflib,subprocess
import numpy as np
from gen import out
from piper import PiperVoice, SynthesisConfig
from faster_whisper import WhisperModel
SH,N=int(sys.argv[1]),int(sys.argv[2])
v=PiperVoice.load('hu_HU-imre-medium.onnx'); m=WhisperModel('medium',compute_type='int8',cpu_threads=4)
def rd(p):
    w=wave.open(p); return np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float32)/32768,w.getframerate()
def load(p):
    a,s=rd(p); n=int(len(a)*16000/s); return np.interp(np.linspace(0,len(a)-1,n),np.arange(len(a)),a).astype(np.float32)
norm=lambda t:re.sub(r'(.)\1+',r'\1',re.sub(r'[^\w]','',t.lower()))
SET=[(1.1,.3,.4),(1.2,.6,.7),(1.0,.667,.8),(1.05,.5,.6),(1.15,.4,.5),(1.0,.4,.4),(1.15,.15,.2),(1.1,.667,.6),(1.25,.4,.4),(.95,.5,.6)]
os.makedirs('ki',exist_ok=True); log=[]
OLD={l.split('|')[1]:float(l.split('|')[0]) for l in open('imre_log.txt',encoding='utf-8') if '|' in l}
NUM=lambda d:'Az ára' in d or 'állás' in d or 'eredmény' in d or 'millió' in d
todo=[(h,x) for h,x in sorted(out.items()) if OLD.get(h,0)<(.6 if NUM(x[0]) else .86)]
print(len(todo))
for k,(h,(d,s)) in enumerate(todo):
    if k%N!=SH: continue
    must=[w for w in('zsolt','niki','máté','réka') if w in d.lower()]; best=None
    for i,(a,b,c) in enumerate(SET):
        p=f'{h}_{i}.wav'
        with wave.open(p,'wb') as f: v.synthesize_wav(s,f,syn_config=SynthesisConfig(length_scale=a,noise_scale=b,noise_w_scale=c))
        x=' '.join(q.text.strip() for q in m.transcribe(load(p),language='hu',beam_size=3)[0]); y=norm(x)
        r=max(difflib.SequenceMatcher(None,norm(t),y).ratio() for t in(d,s))
        if must and not all(w in y for w in must): r-=.3
        if best is None or r>best[0]: best=(r,p,x)
        if r>=.97: break
    a,sr=rd(best[1]); e=np.where(np.abs(a)>.012)[0]; a=a[max(0,e[0]-600):e[-1]+1500]
    q=np.sqrt(np.mean(a[np.abs(a)>.02]**2)); a=np.clip(a/q*.15,-.97,.97)
    with wave.open(f'ki/{h}.wav','wb') as f: f.setnchannels(1);f.setsampwidth(2);f.setframerate(sr);f.writeframes((a*32767).astype(np.int16).tobytes())
    log.append(f'{best[0]:.2f}|{h}|{d}|{best[2]}'); print(log[-1],flush=True)
open(f'ki/log_{SH}.txt','w',encoding='utf-8').write('\n'.join(log)+'\n')
