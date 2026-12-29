#include <onnxruntime_cxx_api.h>
void dream(string input,string dest,mt19937& rng,int steps){
 Ort::Env env(ORT_LOGGING_LEVEL_ERROR,"dream");
 Ort::SessionOptions opt;opt.SetIntraOpNumThreads(4);opt.SetInterOpNumThreads(1);
 opt.DisableCpuMemArena();opt.DisableMemPattern();opt.SetGraphOptimizationLevel(GraphOptimizationLevel::ORT_ENABLE_BASIC);
 auto cpu=Ort::MemoryInfo::CreateCpu(OrtArenaAllocator,OrtMemTypeDefault);
 auto tensor=[&](V& v,vector<int64_t> shape){return Ort::Value::CreateTensor<float>(cpu,v.data(),v.size(),shape.data(),shape.size());};
 V h(24*2048),mask(24),t(1),size{512,512},x(4*64*128);
 ifstream f(input,ios::binary);f.read((char*)h.data(),h.size()*4);f.read((char*)mask.data(),mask.size()*4);
 check(bool(f)&&mask[0]==1,"encoder data");stats(h);note("condition");
 normal_distribution<float> gaussian;
 for(int y=0;y<256;y++)for(int i=0;i<64;i++)x[128*y+i]=gaussian(rng);
 auto sigma=[](float v){float k=expf(.63f);return v*k/(1+(k-1)*v);};
 {
  Ort::Session u(env,"unet_512_fp32.onnx",opt);note("unet");
  const char* keys[]={"sample","timestep","encoder_hidden_states","encoder_attention_mask","time_ids"};
  const char* out[]={"output"};
  Ort::Value arr[]={tensor(x,{1,4,64,128}),tensor(t,{1}),tensor(h,{1,24,2048}),tensor(mask,{1,24}),tensor(size,{1,2})};
  for(int j=0;j<steps;j++){
   float current=sigma(float(steps-j)/steps),next=sigma(float(steps-j-1)/steps);t[0]=current*1000;
   auto r=u.Run(Ort::RunOptions{nullptr},keys,arr,5,out,1);
   const float* noise=r[0].GetTensorData<float>();
   for(int y=0;y<256;y++)for(int i=0;i<64;i++)x[128*y+i]+=(next-current)*noise[128*y+i];
   note("step");
  }
 }
 V z;for(int y=0;y<256;y++)z.insert(z.end(),x.begin()+128*y,x.begin()+128*y+64);
 stats(z);
 Ort::Session d(env,"decoder_512_fp32.onnx",opt);
 const char* keys[]={"latent"};const char* out[]={"output"};
 auto v=tensor(z,{1,4,64,64});auto r=d.Run(Ort::RunOptions{nullptr},keys,&v,1,out,1);
 const float* ptr=r[0].GetTensorData<float>();V pix(ptr,ptr+3*512*512);
 image(dest,pix,512,.5,.5);
}
