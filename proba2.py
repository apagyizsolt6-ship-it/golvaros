import wave,os,itertools
import numpy as np
from piper import PiperVoice, SynthesisConfig
from faster_whisper import WhisperModel
v=PiperVoice.load('hu_HU-imre-medium.onnx'); m=WhisperModel('medium',compute_type='int8',cpu_threads=4)
def load(p):
    w=wave.open(p);a=np.frombuffer(w.readframes(w.getnframes()),np.int16).astype(np.float32)/32768;s=w.getframerate();n=int(len(a)*16000/s);return np.interp(np.linspace(0,len(a)-1,n),np.arange(len(a)),a).astype(np.float32)
T={'taps':['Állva tapsol az egész stadion!','Állva tapssol az egész stadion!','Állva tap-sol az egész stadion!','Állva tap sol az egész stadion!','Állva tapszol az egész stadion!','Állva tabsol az egész stadion!'],
'kapus':['Ott van a kapus, és véd!','Ott van a kapuss, és véd!','Ott van a kapus és véd!','Ott van a kapúss, és véd!','A kapus csak nézte!','A kapuss csak nézte!','A kapús csak nézte!'],
'lyon':['Itt támad a Lion!','Itt támad a Lijon!','Itt támad a Lijón!','Itt támad a Lí-on!','Itt támad a Li on!','Itt támad a Lyon!']}
os.makedirs('ki2',exist_ok=True)
for k,L in T.items():
    for i,t in enumerate(L):
        print('##',k,i,t,v.phonemize(t),flush=True)
        for j,(a,b,c) in enumerate([(1.1,.3,.4),(1.15,.15,.2),(1.2,.5,.5)]):
            p=f'ki2/{k}_{i}_{j}.wav'
            with wave.open(p,'wb') as f: v.synthesize_wav(t,f,syn_config=SynthesisConfig(length_scale=a,noise_scale=b,noise_w_scale=c))
            print('   ',j,' '.join(q.text.strip() for q in m.transcribe(load(p),language='hu',beam_size=3)[0]),flush=True)
