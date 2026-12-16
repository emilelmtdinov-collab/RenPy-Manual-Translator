
import os
import re
import json
import traceback

VERSION = 4

# Ren'Py dəyişənləri və formatlama işarələri
PLACEHOLDER_RE = re.compile(
    r"\[[^\]]+\]|\{[^{}]*\}"
)

# Tərcümə edilməməli fayl uzantıları
ASSET_EXTENSIONS = (
    ".png", ".jpg", ".jpeg", ".webp", ".gif",
    ".ogg", ".mp3", ".wav", ".mp4", ".webm",
    ".rpyc", ".ttf", ".otf", ".woff", ".woff2"
)

# Kod blokları
SKIP_BLOCK_RE = re.compile(
    r"^(init\s+python|python|style|transform|"
    r"layeredimage|image|define|default|"
    r"screen\s+.*?python)\b"
)

# Ren'Py menyu sətri
MENU_RE = re.compile(
    r"""^\s*(["'])(.*?)\1\s*:\s*(?:#.*)?$"""
)

# Ekran daxilində görünən mətnlər
SCREEN_TEXT_RE = re.compile(
    r"""^\s*(text|textbutton|label|button)\s+"""
    r"""(?:_\(\s*)?["'](.*?)["']\s*\)?"""
)

# Ekran daxilində tərcümə funksiyaları
SCREEN_TRANSLATE_RE = re.compile(
    r"""^\s*(?:old|new|confirm|narrator|"""
    r"""message|prompt|tooltip)\s+"""
    r"""_\(\s*["'](.*?)["']\s*\)"""
)

# Ümumi tərcümə funksiyaları
TRANSLATE_RE = re.compile(
    r"""_\(\s*["'](.*?)["']\s*\)"""
)

# Ren'Py dialoqları
DIALOGUE_RE = re.compile(
    r"""^\s*([A-Za-z_][A-Za-z0-9_.]*)?\s*"""
    r"""(["'])(.*?)\2\s*(?:#.*)?$"""
)

# Ren'Py koduna bənzəyən başlanğıclar
CODE_PREFIX_RE = re.compile(
    r"^(if|elif|else|while|for|return|"
    r"jump|call|label|show|hide|scene|"
    r"play|queue|stop|pause|with|"
    r"window|voice|image|define|default|"
    r"init|python|screen|use|style|"
    r"transform|add|on|key|timer|"
    r"action|sensitive|selected|"
    r"at|zorder|modal|tag|has|"
    r"fixed|hbox|vbox|frame|"
    r"viewport|grid|side|"
    r"input|bar|vbar|hotspot|"
    r"imagemap|drag|draggroup|"
    r"mousearea|imagebutton|"
    r"keymap|config|persistent)\b"
)

INVALID_SPEAKERS = {
    "if", "elif", "else", "while", "for",
    "return", "jump", "call", "label",
    "show", "hide", "scene", "play",
    "queue", "stop", "pause", "with",
    "window", "voice", "image", "define",
    "default", "init", "python", "screen",
    "use", "style", "transform", "add",
    "on", "key", "timer", "action",
    "sensitive", "selected", "at",
    "zorder", "modal", "tag", "has",
    "fixed", "hbox", "vbox", "frame",
    "viewport", "grid", "side", "input",
    "bar", "vbar", "hotspot", "imagemap",
    "drag", "draggroup", "mousearea"
}


def decode_text(value):
    """Mətn daxilindəki escape simvollarını açır."""
    try:
        return bytes(value, "utf-8").decode(
            "unicode_escape"
        )
    except Exception:
        return value


def has_letters(text):
    return bool(re.search(r"[A-Za-zÀ-ÿ]", text))


def is_placeholder_only(text):
    cleaned = PLACEHOLDER_RE.sub("", text)
    return not has_letters(cleaned)


def is_asset_path(text):
    lower = text.lower().strip()

    if lower.endswith(ASSET_EXTENSIONS):
        return True

    prefixes = (
        "images/", "image/", "audio/",
        "music/", "sounds/", "videos/",
        "fonts/", "gui/", "tl/"
    )

    return lower.startswith(prefixes)


def is_code_like(text):
    value = text.strip()

    if not value:
        return True

    if CODE_PREFIX_RE.match(value):
        return True

    if value.startswith("#"):
        return True

    if value.startswith("$"):
        return True

    if " = " in value and not value.startswith("="):
        return True

    return False


def is_translatable_text(text, allow_short=False):
    if not text:
        return False

    text = text.strip()

    if len(text) < 2:
        return False

    if not has_letters(text):
        return False

    if is_placeholder_only(text):
        return False

    if is_asset_path(text):
        return False

    if text.startswith("http://") or text.startswith("https://"):
        return False

    if "\n" in text and len(text) > 1000:
        return False

    if not allow_short and len(text) < 3:
        return False

    return True


def make_item(file_path, line_number, speaker, original, item_type):
    original = original.strip()

    if not is_translatable_text(
        original,
        allow_short=(item_type in ("menu", "screen_text", "ui_text"))
    ):
        return None

    return {
        "file": file_path.replace("\\", "/"),
        "line": line_number,
        "speaker": speaker or "",
        "original": original,
        "translated": "",
        "type": item_type
    }


def get_indent(line):
    return len(line) - len(line.lstrip())


def analyze_file(file_path, root_folder):
    results = []

    relative_path = os.path.relpath(
        file_path, root_folder
    ).replace("\\", "/")

    try:
        with open(
            file_path,
            "r",
            encoding="utf-8-sig",
            errors="replace"
        ) as file:
            lines = file.readlines()

    except Exception:
        return results

    skip_indent = None
    skip_screen_python = False
    current_block = None

    for index, raw_line in enumerate(lines):
        line_number = index + 1
        line = raw_line.rstrip("\n\r")

        stripped = line.strip()

        if not stripped or stripped.startswith("#"):
            continue

        indent = get_indent(line)

        # Kod blokundan çıxış
        if skip_indent is not None:
            if indent > skip_indent:
                continue

            skip_indent = None
            skip_screen_python = False

        # Python/style/transform bloklarını ötür
        if SKIP_BLOCK_RE.match(stripped):
            skip_indent = indent
            continue

        # Screen daxilində python: bloku
        if stripped.startswith("python:") and current_block == "screen":
            skip_indent = indent
            skip_screen_python = True
            continue

        # Menyu bloku
        if stripped == "menu:":
            current_block = "menu"
            continue

        # Screen bloku
        if stripped.startswith("screen ") and stripped.endswith(":"):
            current_block = "screen"
            continue

        # Label yeni blok başladır
        if stripped.startswith("label ") and stripped.endswith(":"):
            current_block = "label"
            continue

        # Menu seçimləri
        if current_block == "menu":
            menu_match = MENU_RE.match(line)

            if menu_match:
                text = decode_text(menu_match.group(2))

                item = make_item(
                    relative_path,
                    line_number,
                    "",
                    text,
                    "menu"
                )

                if item:
                    results.append(item)

                continue

        # Screen mətnləri
        if current_block == "screen":
            screen_match = SCREEN_TEXT_RE.match(line)

            if screen_match:
                command = screen_match.group(1)
                text = decode_text(screen_match.group(2))

                item = make_item(
                    relative_path,
                    line_number,
                    command,
                    text,
                    "screen_text"
                )

                if item:
                    results.append(item)

                continue

            translate_match = SCREEN_TRANSLATE_RE.match(line)

            if translate_match:
                text = decode_text(
                    translate_match.group(1)
                )

                item = make_item(
                    relative_path,
                    line_number,
                    "",
                    text,
                    "ui_text"
                )

                if item:
                    results.append(item)

                continue

        # _() tərcümə funksiyası
        translate_match = TRANSLATE_RE.search(line)

        if translate_match:
            text = decode_text(
                translate_match.group(1)
            )

            item = make_item(
                relative_path,
                line_number,
                "",
                text,
                "ui_text"
            )

            if item:
                results.append(item)

            continue

        # Ekran və ya kod sətrini dialoq kimi götürmə
        if current_block == "screen":
            continue

        if is_code_like(stripped):
            continue

        # Dialoq və hekayə mətni
        dialogue_match = DIALOGUE_RE.match(line)

        if dialogue_match:
            speaker = dialogue_match.group(1) or ""
            text = dialogue_match.group(3)

            if speaker.lower() in INVALID_SPEAKERS:
                continue

            text = decode_text(text)

            if speaker:
                item_type = "dialogue"
            else:
                item_type = "narration"

            item = make_item(
                relative_path,
                line_number,
                speaker,
                text,
                item_type
            )

            if item:
                results.append(item)

    return results


def analyze_folder(input_folder, output_json):
    """Bütün .rpy fayllarını analiz edib JSON yaradır."""

    all_items = []
    seen = set()

    for current_root, dirs, files in os.walk(input_folder):
        dirs[:] = [
            directory for directory in dirs
            if directory.lower() not in (
                "__pycache__", ".git", "build",
                ".gradle", "assets"
            )
        ]

        for filename in files:
            if not filename.lower().endswith(".rpy"):
                continue

            file_path = os.path.join(
                current_root, filename
            )

            items = analyze_file(
                file_path, input_folder
            )

            for item in items:
                key = (
                    item["file"],
                    item["line"],
                    item["original"]
                )

                if key in seen:
                    continue

                seen.add(key)
                all_items.append(item)

    # ID-lər
    for index, item in enumerate(all_items, start=1):
        item["id"] = index

    output = {
        "version": VERSION,
        "total": len(all_items),
        "translations": all_items
    }

    output_directory = os.path.dirname(output_json)

    if output_directory:
        os.makedirs(output_directory, exist_ok=True)

    with open(
        output_json,
        "w",
        encoding="utf-8"
    ) as file:
        json.dump(
            output,
            file,
            ensure_ascii=False,
            indent=2
        )

    return output


def main():
    import sys

    if len(sys.argv) < 3:
        print(
            "İstifadə: python rpy_analyzer.py "
            "input_folder output.json"
        )
        return

    input_folder = sys.argv[1]
    output_json = sys.argv[2]

    result = analyze_folder(
        input_folder,
        output_json
    )

    print("Version:", VERSION)
    print("Tapılan mətn:", result["total"])
    print("JSON yaradıldı:", output_json)


if __name__ == "__main__":
    try:
        main()
    except Exception:
        traceback.print_exc()
