import subprocess,glob
for l in open('lines.txt',encoding='utf-8'):
    n,r,t=l.rstrip('\n').split('|')
    subprocess.run(['python','-m','piper','-m','hu_HU-imre-medium','--length-scale',r,'-f',f'hang/{n}.wav','--',t],check=True)
from faster_whisper import WhisperModel
m=WhisperModel('medium',compute_type='int8')
with open('hang/atirat.txt','w',encoding='utf-8') as f:
    for p in sorted(glob.glob('hang/*.wav')):
        s,_=m.transcribe(p,language='hu',beam_size=5)
        f.write(p[5:7]+'|'+' '.join(x.text.strip() for x in s)+'\n')
