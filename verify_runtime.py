from pathlib import Path
import hashlib,sys
root=Path(__file__).resolve().parent
bad=[]
for row in (root/"runtime.sha256").read_text().splitlines():
    digest,name=row.split("  ",1)
    f=root/name
    if not f.is_file():
        bad.append(name)
        continue
    with f.open("rb") as h:
        if hashlib.file_digest(h,"sha256").hexdigest()!=digest:
            bad.append(name)
if bad:
    sys.exit("Fehlt oder verändert\n"+"\n".join(bad))
print("Laufzeitdateien geprüft.")
