import wave,re,os,shutil
import numpy as np
from piper import PiperVoice, SynthesisConfig
from faster_whisper import WhisperModel
v=PiperVoice.load('hu_HU-imre-medium.onnx'); m=WhisperModel('medium',compute_type='int8')
def rd(p):
    w=wave.open(p); return np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float32)/32768,w.getframerate()
def load(p):
    a,s=rd(p); n=int(len(a)*16000/s); return np.interp(np.linspace(0,len(a)-1,n),np.arange(len(a)),a).astype(np.float32)
T=['Ez gól!','Ez góól!','Ez góóól!','És ez gól!','Igen, ez gól!','Ez az, gól!','Ez gól, ez gól, ez gól!','Ez hatalmas gól!','Ez gyönyörű gól!','Ez óriási gól!','Az gól!','Bent van a labda, ez gól!']
SET=[(1.0,.667,.8),(1.3,.5,.6),(1.6,.5,.6),(2.0,.5,.6),(2.0,.2,.2),(2.6,.4,.4)]
for d in('proba','hang'): shutil.rmtree(d,ignore_errors=True)
os.makedirs('hang'); out=[]
for k,t in enumerate(T):
    for i,(a,b,c) in enumerate(SET):
        p=f'hang/{k:02d}_{i}.wav'
        with wave.open(p,'wb') as f: v.synthesize_wav(t,f,syn_config=SynthesisConfig(length_scale=a,noise_scale=b,noise_w_scale=c))
        s=list(m.transcribe(load(p),language='hu',beam_size=5,word_timestamps=True)[0])
        x=' '.join(q.text.strip() for q in s); w=[(z.word.strip(),round(float(z.start),2),round(float(z.end),2),round(float(z.probability),2)) for q in s for z in (q.words or []) if 'gól' in z.word.lower()]
        out.append(f'{k:02d}_{i} {"OK" if w else "--"} {len(rd(p)[0])/22050:.2f}s | {t} | {x} | {w}')
open('hang/atirat.txt','w',encoding='utf-8').write('\n'.join(out)+'\n')
