import subprocess,glob
for l in open('lines.txt',encoding='utf-8'):
    n,r,t=l.rstrip('\n').split('|')
    subprocess.run(['python','-m','piper','-m','hu_HU-imre-medium','--length-scale',r,'-f',f'hang/{n}.wav','--',t],check=True)
from faster_whisper import WhisperModel
import wave,numpy as np
def load(p):
    w=wave.open(p); a=np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float32)/32768
    n=int(len(a)*16000/w.getframerate()); return np.interp(np.linspace(0,len(a)-1,n),np.arange(len(a)),a).astype(np.float32)
m=WhisperModel('medium',compute_type='int8')
with open('hang/atirat.txt','w',encoding='utf-8') as f:
    for p in sorted(glob.glob('hang/*.wav')):
        s,_=m.transcribe(load(p),language='hu',beam_size=5)
        f.write(p[5:7]+'|'+' '.join(x.text.strip() for x in s)+'\n')
