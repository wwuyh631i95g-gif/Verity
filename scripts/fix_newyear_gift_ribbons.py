from pathlib import Path
# Idempotent source patch: normalize gift-ribbon drawing to Compose Offset + Size overloads.
# Rebuild marker: keep the three New Year APK editions on the same source revision.
import sys

root = Path(sys.argv[1] if len(sys.argv) > 1 else "Verity-main")
path = root / "app/src/main/java/dev/veriti/app/NewYear2027Screen.kt"
source = path.read_text(encoding="utf-8")
old = """        drawRoundRect(Color(0xFFE4BD66), androidx.compose.ui.geometry.Rect(cx - 5.dp.toPx(), baseTop, cx + 5.dp.toPx(), size.height * .88f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
        drawRoundRect(Color(0xFFE4BD66), androidx.compose.ui.geometry.Rect(size.width * .18f, size.height * .61f, size.width * .82f, size.height * .70f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))"""
new = """        val verticalRibbon = androidx.compose.ui.geometry.Rect(cx - 5.dp.toPx(), baseTop, cx + 5.dp.toPx(), size.height * .88f)
        drawRoundRect(Color(0xFFE4BD66), verticalRibbon.topLeft, verticalRibbon.size, cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
        val horizontalRibbon = androidx.compose.ui.geometry.Rect(size.width * .18f, size.height * .61f, size.width * .82f, size.height * .70f)
        drawRoundRect(Color(0xFFE4BD66), horizontalRibbon.topLeft, horizontalRibbon.size, cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))"""
if old in source:
    source = source.replace(old, new, 1)
elif new not in source:
    raise SystemExit("Animated gift box ribbon patch point was not found")
path.write_text(source, encoding="utf-8")
print("Gift box ribbon geometry fixed.")
