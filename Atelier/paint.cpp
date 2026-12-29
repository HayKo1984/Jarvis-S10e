#include <MNN/Interpreter.hpp>
#include <MNN/Tensor.hpp>
#include <cmath>
#include <cstdio>
#include <cstdlib>
#include <fstream>
#include <random>
#include <chrono>
#include <sys/resource.h>
#include <unistd.h>
#include <algorithm>
#include <memory>
#include <vector>
#include <map>
#include <stdexcept>
using namespace std;
using V=vector<float>;using D=vector<int>;
using Clock=chrono::steady_clock;
auto started=Clock::now();
void note(string label){
 rusage r{};getrusage(RUSAGE_SELF,&r);
 fprintf(stderr,"stage %s %.2fs %ld KiB\n",label.c_str(),chrono::duration<double>(Clock::now()-started).count(),r.ru_maxrss);
}
void check(bool good,string msg){if(!good)throw runtime_error(msg);}
void stats(const V& x){
 double mean=0,sq=0;for(float v:x){check(isfinite(v),"nonfinite");mean+=v;sq+=double(v)*v;}
 fprintf(stderr,"range %.3f %.3f mean %.3f sd %.3f\n",*min_element(x.begin(),x.end()),*max_element(x.begin(),x.end()),mean/x.size(),sqrt(max(0.,sq/x.size()-pow(mean/x.size(),2))));
}
void image(const string& path,const V& x,int w,float mult=1,float bias=0){
 check(x.size()==3*w*w,"pixel count");stats(x);
 ofstream o(path,ios::binary);check(bool(o),"output");
 for(int i=0;i<w*w;i++)for(int k=0;k<3;k++)o.put((char)roundf(255*clamp(x[k*w*w+i]*mult+bias,0.f,1.f)));
 check(bool(o),"write");note("done");
}
#ifndef DREAM
using namespace MNN;
struct Graph{
 unique_ptr<Interpreter> net;
 Session* s;map<string,Tensor*> in;
 Graph(string p){
  note(p);
  net.reset(Interpreter::createFromFile(p.c_str()));check(net!=nullptr,p);
  string ext=p+".weight";if(!access(ext.c_str(),R_OK))net->setExternalFile(ext.c_str());
  if(p=="sdxs-ds-unet.mnn")net->setSessionHint(Interpreter::WINOGRAD_MEMORY_LEVEL,0);
  ScheduleConfig cfg; BackendConfig opts;cfg.type=MNN_FORWARD_CPU;cfg.numThread=4;
  opts.memory=BackendConfig::Memory_Low; opts.precision=BackendConfig::Precision_High;cfg.backendConfig=&opts;
  s=net->createSession(cfg);check(s!=nullptr,"session");
  in=net->getSessionInputAll(s);
  for(auto [k,t]:in){fprintf(stderr,"input %s %d: ",k.c_str(),int(t->getType().code));for(int a:t->shape())fprintf(stderr,"%d ",a);fprintf(stderr,"\n");}
 }
 void shape(string k,D d){check(in.count(k),"missing "+k);net->resizeTensor(in.at(k),d);}
 void ready(){net->resizeSession(s);net->releaseModel();note("ready");}
 V run(map<string,const V*> data){
  for(auto [k,t]:in){
   Tensor h(t,Tensor::CAFFE);int n=h.elementSize();check(n>0&&n<=25000000,"size "+k);
   if(k.rfind("adapter",0)==0)memset(h.host<float>(),0,h.size());
   else{
    check(data.count(k),"input "+k);
    const V& x=*data.at(k);check(n==(int)x.size(),"shape "+k+" "+to_string(n)+" vs "+to_string(x.size()));
    if(h.getType().code==halide_type_int)copy(x.begin(),x.end(),h.host<int>());
    else copy(x.begin(),x.end(),h.host<float>());
   }
   t->copyFromHostTensor(&h);
  }
  check(net->runSession(s)==NO_ERROR,"inference");
  auto t=net->getSessionOutput(s,nullptr);check(t!=nullptr,"no output");
  Tensor h(t,Tensor::CAFFE);t->copyToHostTensor(&h);check(h.elementSize()>0,"empty");
  V x(h.host<float>(),h.host<float>()+h.elementSize());stats(x);note("result");return x;
 }
};
float alpha(int t){
 double a=1;for(int j=0;j<=t;j++)a*=1-pow(sqrt(.00085)+(sqrt(.012)-sqrt(.00085))*j/999.,2);return a;
}
void stable(bool lcm,string input,string dest,mt19937& rng,int w,int steps){
 const int d=w/8;V ids(77),e,latent(4*d*d);ifstream f(input);for(auto& i:ids)check(bool(f>>i),"tokens");
 string prefix=lcm?"":"sdxs-ds-";
 {Graph enc(prefix+"text_encoder.mnn");enc.ready();e=enc.run({{lcm?"input_ids":"ids",&ids}});}
 normal_distribution<float> gaussian;
 for(auto& x:latent)x=gaussian(rng);
 {Graph model(prefix+"unet.mnn");
  string xkey=lcm?"sample":"x",tkey=lcm?"timestep":"t",ekey=lcm?"ctx":"e";
  model.shape(xkey,{1,4,d,d});
  if(lcm)for(int j=0;j<4;j++)model.shape("adapter"+to_string(j),{1,min(320<<j,1280),d>>j,d>>j});
  model.ready();
  for(int step=0;step<steps;step++){
   int t=999-20*(50*step/steps);
   V time{float(t)};V noise=model.run({{xkey,&latent},{tkey,&time},{ekey,&e}});
   check(noise.size()==latent.size(),"noise");
   float a=alpha(t),next=alpha(999-20*(50*(step+1)/steps));
   for(int i=0;i<(int)noise.size();i++){
    float estimate=(latent[i]-sqrtf(1-a)*noise[i])/sqrtf(a);
    latent[i]=step+1==steps?estimate:sqrtf(next)*estimate+sqrtf(1-next)*gaussian(rng);
   }
  }
 }
 {Graph vae(lcm?"taesd_decoder.mnn":prefix+"vae_decoder.mnn");string k=lcm?"latent":"z";vae.shape(k,{1,4,d,d});vae.ready();auto pix=vae.run({{k,&latent}});image(dest,pix,w);}
}
#include "sana.inc"
#else
#include "dream.inc"
#endif
int main(int argc,char** argv){
 try{
  check(argc==7,"args");mt19937 rng(atoi(argv[4]));int w=atoi(argv[5]),steps=atoi(argv[6]);
  check((w==384||w==512||w==1024)&&steps>=1&&steps<=8,"settings");
#ifndef DREAM
  if(string(argv[1])=="sana")sana(argv[2],argv[3],rng,steps);
  else stable(string(argv[1])=="lcm",argv[2],argv[3],rng,w,steps);
#else
  dream(argv[2],argv[3],rng,steps);
#endif
  return 0;
 }catch(const exception& e){fprintf(stderr,"error %s\n",e.what());return 2;}
}


