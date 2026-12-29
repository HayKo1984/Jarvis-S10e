from pathlib import Path
import sys,json,gguf
from safetensors.numpy import load_file
p=Path(sys.argv[1])
assert json.loads((p/'result.json').read_text())['candidate']
values=load_file(p/'adapter/adapter_model.safetensors')
w=gguf.GGUFWriter(p/'router.gguf','qwen2')
w.add_type('adapter')
w.add_string('adapter.type','lora')
w.add_float32('adapter.lora.alpha',8.0)
for k,v in values.items():
 assert k.startswith('base_model.model.model.layers.27.mlp.down_proj.lora_')
 w.add_tensor('blk.27.ffn_down.weight.'+k.split('.')[-2].lower(),v)
w.write_header_to_file()
w.write_kv_data_to_file()
w.write_tensors_to_file()
w.close()
