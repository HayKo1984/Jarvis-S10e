from pathlib import Path
from zipfile import ZipFile, ZIP_STORED, ZIP_DEFLATED
# Keep Android asset paths portable. Already-compressed archives are stored verbatim.
with ZipFile("base.apk","a") as apk:
    apk.write("obj/classes.dex","classes.dex",compress_type=ZIP_DEFLATED)
    for folder in ("assets","lib"):
        for path in sorted(Path(folder).rglob("*")):
            if path.is_file():
                apk.write(path,path.as_posix(),compress_type=ZIP_DEFLATED if path.suffix==".so" else ZIP_STORED)
