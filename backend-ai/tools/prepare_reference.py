"""Reproduce the package-only math-kernel adaptation from the pinned vendored sources.
ModelInference is deliberately replaced by the request-local EmbeddedModel adapter.
"""
from pathlib import Path
import json
root=Path(__file__).resolve().parents[1]
dest=root/'src/main/java/com/infocrm/ai/model';dest.mkdir(parents=True,exist_ok=True)
for source in (root/'vendor/upstream').glob('*.java'):
    if source.name=='ModelInference.java':continue
    text=source.read_text(encoding='utf-8')
    # Header parsing in the reference assumes compact JSON. Parse real safetensors JSON safely.
    if source.name=='ModelBinLoader.java':
        start=text.index('        TreeMap<String, WeightTensor> result = new TreeMap<>();',text.index('static TreeMap<String, WeightTensor> parseHeader'))
        end=text.index('\n    private static int findMatchingBrace',start)
        text=text[:start]+'''        TreeMap<String, WeightTensor> result = new TreeMap<>();
        try {
            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            var header = mapper.readTree(headerJson);
            var fields = header.fields();
            while (fields.hasNext()) {
                var field = fields.next(); if (field.getKey().equals("__metadata__")) continue;
                var value = field.getValue(); WeightTensor tensor = new WeightTensor();
                tensor.name = field.getKey(); tensor.dtype = value.path("dtype").asText();
                tensor.shape = mapper.convertValue(value.get("shape"), int[].class);
                long[] offsets = mapper.convertValue(value.get("data_offsets"), long[].class);
                if(offsets.length != 2 || offsets[0] < 0 || offsets[1] < offsets[0]) throw new IllegalArgumentException("Invalid tensor offsets");
                tensor.fileOffset = Math.addExact(start, offsets[0]); tensor.size = offsets[1]-offsets[0];
                validateTensorSize(tensor); result.put(tensor.name, tensor);
            }
            return result;
        } catch (java.io.IOException e) {throw new IllegalArgumentException("Invalid safetensors header", e);}
    }
''' +text[end:]
    (dest/source.name).write_text('package com.infocrm.ai.model;\n\n'+text,encoding='utf-8')
# Snapshot only the approved module role/domain metadata. No build dependency on the CRM project.
catalog=json.loads((root.parent/'backend/src/main/resources/catalog.json').read_text())
names={'clients','contactclients','contracts','interactionservices','interactionlogs','requests'}
(root/'src/main/resources/crm-modules.json').write_text(json.dumps([{k:r[k] for k in ['name','roles','domain']} for r in catalog if r['name'] in names],indent=2))
print('Prepared pinned math kernels and approved CRM module metadata')
