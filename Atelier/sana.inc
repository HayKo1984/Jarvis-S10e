void sana(string input,string dest,mt19937& rng,int steps){
 ifstream f(input),emb("gemma/token_emb.bin",ios::binary);
 // gemma_chunk0 already multiplies the embedding by 48.
 V hidden(506*2304),mask(506*506),pad(300);
 for(int i=0;i<506;i++){
  int id;check(bool(f>>id)&&id>=0&&id<256000,"gemma token");
  __fp16 row[2304];emb.seekg(4608LL*id);emb.read((char*)row,sizeof(row));check(bool(emb),"gemma embeddings");
  for(int j=0;j<2304;j++)hidden[i*2304+j]=float(row[j]);
  if(i==0||i>=207)pad[i==0?0:i-206]=id?1:0;
  for(int j=0;j<506;j++)mask[j*506+i]=(i>j||!id)?-10000.f:0.f;
 }
 for(int j=0;j<4;j++){
  Graph net("gemma/gemma_chunk"+to_string(j)+".mnn");net.ready();
  hidden=net.run({{"hidden_states",&hidden},{"attention_mask",&mask}});
  check(hidden.size()==506*2304,"gemma shape");
 }
 hidden.erase(hidden.begin()+2304,hidden.begin()+207*2304);
 V latent(32*32*32),t{1},guide{.45f};normal_distribution<float> gaussian;
 for(auto& x:latent)x=gaussian(rng);
 {
  Graph net("dit.mnn");net.ready();
  check(steps==1||steps==2,"SANA step count");
  // Work in units of sigma_data. The decoder graph applies 1/0.41407.
  for(int step=0;step<steps;step++){
   float theta=step==0?1.57079632679f:1.3f;
   float s=sinf(theta),c=cosf(theta),u=s/(s+c);
   t[0]=u;
   float q=u*u+(1-u)*(1-u);
   V z=latent;for(auto& x:z)x*=sqrtf(q);
   V y=net.run({{"hidden_states",&z},{"encoder_hidden_states",&hidden},{"encoder_attention_mask",&pad},{"timestep",&t},{"guidance",&guide}});
   check(y.size()==latent.size(),"noise shape");
   for(int i=0;i<latent.size();i++){
    float pred=c*latent[i]-s*((1-2*u)*z[i]+q*y[i]);
    latent[i]=step+1==steps?pred:cosf(1.3f)*pred+sinf(1.3f)*gaussian(rng);
   }
  }
 }
 Graph decoder("vae_decoder_tile.mnn");decoder.ready();V tile(32*20*20),pix(3*1024*1024);
 for(int y:{0,1})for(int x:{0,1}){
  for(int k=0;k<32;k++)for(int j=0;j<20;j++)
   copy_n(latent.data()+k*1024+(j+12*y)*32+12*x,20,tile.data()+k*400+j*20);
  V a=decoder.run({{"latent",&tile}});check(a.size()==3*640*640,"tile");
  for(int k=0;k<3;k++)for(int j=0;j<512;j++)
   copy_n(a.data()+k*640*640+(j+128*y)*640+128*x,512,pix.data()+k*1024*1024+(512*y+j)*1024+512*x);
 }
 image(dest,pix,1024,.5,.5);
}
