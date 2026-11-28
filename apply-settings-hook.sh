#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail
FILE="app/src/main/java/bd/vidmax/app/ui/screens/Screens.kt"
python - <<'PY'
from pathlib import Path
p = Path("app/src/main/java/bd/vidmax/app/ui/screens/Screens.kt")
s = p.read_text(encoding="utf-8")
imp = "import bd.vidmax.app.ui.search.OwnCatalogSettingsCard\n"
if imp not in s:
    lines = s.splitlines()
    lines.insert(1, imp.rstrip())
    s = "\n".join(lines) + "\n"
needle = '        Text("VidMax BD • Version 1.0.0",'
if "OwnCatalogSettingsCard()" not in s:
    s = s.replace(needle, '        OwnCatalogSettingsCard()\n' + needle)
p.write_text(s, encoding="utf-8")
PY
