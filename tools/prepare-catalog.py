from pathlib import Path
import hashlib

root = Path(__file__).resolve().parents[1] / 'content'
# Stable pack IDs and explicit versions. Increment version when changing bytes.
specs = [('roma-essentials', 1, 'packs/roma-essentials-v1.tsv', 'Рим: транспорт, жильё и повседневные фразы')]
rows = ['PARLO-CATALOG\t1']
for ident, version, path, title in specs:
    data = (root / path).read_bytes()
    rows.append('\t'.join(map(str,(ident, version, 'phrases', path, hashlib.sha256(data).hexdigest(), len(data), title))))
(root / 'catalog.tsv').write_text('\n'.join(rows)+'\n', encoding='utf-8', newline='\n')
