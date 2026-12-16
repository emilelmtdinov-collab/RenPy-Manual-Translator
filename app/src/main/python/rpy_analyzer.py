
import os
import re
import json
import traceback

VERSION = 8

PLACEHOLDER_RE = re.compile(
    r"\[[^\]]+\]|\{[^{}]*\}"
)

ASSET_EXTENSIONS = (
    ".png", ".jpg", ".jpeg", ".webp", ".gif",
    ".ogg", ".mp3", ".wav", ".mp4", ".webm",
    ".rpyc", ".ttf", ".otf", ".woff", ".woff2"
)

SKIP_DIRS = {
    "__pycache__", ".git", "build", ".gradle"
}

SKIP_BLOCK_RE = re.compile(
    r"^(init\s+python|python|style|transform|"
    r"layeredimage|image|define|default)\b"
)

CODE_PREFIX_RE = re.compile(
    r"^(if|elif|else|while|for|return|jump|call|"
    r"label|show|hide|scene|play|queue|stop|pause|"
    r"with|window|voice|image|define|default|init|"
    r"python|screen|use|style|transform|add|on|key|"
    r"timer|action|sensitive|selected|at|zorder|"
    r"modal|tag|has|fixed|hbox|vbox|frame|viewport|"
    r"grid|side|input|bar|vbar|hotspot|imagemap|"
    r"drag|draggroup|mousearea|imagebutton|"
    r"keymap|config|persistent|text|textbutton|"
    r"button|label)\b"
)

INVALID_SPEAKERS = {
    "if", "elif", "else", "while", "for", "return",
    "jump", "call", "label", "show", "hide", "scene",
    "play", "queue", "stop", "pause", "with", "window",
    "voice", "image", "define", "default", "init",
    "python", "screen", "use", "style", "transform",
    "add", "on", "key", "timer", "action", "sensitive",
    "selected", "at", "zorder", "modal", "tag", "has",
    "text", "textbutton", "button"
}

MENU_RE = re.compile(
    r"""^\s*(["'])(.*?)\1\s*:\s*(?:#.*)?$"""
)

DIALOGUE_RE = re.compile(
    r"""^\s*([A-Za-z_][A-Za-z0-9_.]*)?\s*"""
    r"""(["'])(.*?)\2\s*(?:#.*)?$"""
)

SCREEN_TEXT_RE = re.compile(
    r"""^\s*(text|textbutton|label|button)\s+"""
    r"""(?:_\(\s*)?["'](.*?)["']\s*\)?"""
)

TRANSLATE_RE = re.compile(
    r"""_\(\s*["'](.*?)["']\s*\)"""
)

# Aşkar texniki identifikatorlar
TECHNICAL_RE = re.compile(
    r"^(vertex|fragment|shader|uniform|"
    r"attribute|varying|gl_|pygame|renpy)_"
    r"[A-Za-z0-9_]+$",
    re.IGNORECASE
)

# Kod dəyişənlərinə oxşayan mətnlər
VARIABLE_RE = re.compile(
    r"^[A-Za-z_][A-Za-z0-9_]*$"
)


def classify_category(file_path, item_type):

    path = file_path.replace("\\", "/").lower()

    if (
        "x-renpy" in path
        or "/renpy/common/" in "/" + path
    ):
        return "Ren'Py sistem mətnləri"

    if (
        "x-libs" in path
        or "/libraries/" in "/" + path
        or "/library/" in "/" + path
    ):
        return "Digər mətnlər"

    if item_type in (
        "menu", "screen_text", "ui_text"
    ):
        return "Oyun menyuları"

    if item_type in (
        "dialogue", "narration"
    ):
        return "Oyun mətni"

    return "Digər mətnlər"


def has_letters(text):

    return bool(
        re.search(r"[A-Za-zÀ-ÿ]", text)
    )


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


def is_technical_text(text):

    value = text.strip()

    if TECHNICAL_RE.match(value):
        return True

    # Tək texniki dəyişən adlarını süz
    if VARIABLE_RE.match(value):
        if "_" in value and len(value) < 45:
            return True

    # Shader və kod parçaları
    if value.startswith((
        "gl_", "pygame.", "renpy."
    )):
        return True

    return False


def is_code_like(text):

    value = text.strip()

    if not value:
        return True

    if CODE_PREFIX_RE.match(value):
        return True

    if value.startswith("#") or value.startswith("$"):
        return True

    if " = " in value:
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

    if is_technical_text(text):
        return False

    if text.startswith(("http://", "https://")):
        return False

    if not allow_short and len(text) < 3:
        return False

    return True


def make_item(
    file_path,
    line_number,
    speaker,
    original,
    item_type
):

    original = original.strip()

    allow_short = item_type in (
        "menu", "screen_text", "ui_text"
    )

    if not is_translatable_text(
        original,
        allow_short
    ):
        return None

    return {
        "file": file_path.replace("\\", "/"),
        "line": line_number,
        "speaker": speaker or "",
        "original": original,
        "translated": "",
        "type": item_type,
        "category": classify_category(
            file_path,
            item_type
        )
    }


def get_indent(line):

    return len(line) - len(line.lstrip())


def analyze_file(file_path, root_folder):

    results = []

    relative_path = os.path.relpath(
        file_path,
        root_folder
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
    current_block = "normal"
    block_indent = -1

    for index, raw_line in enumerate(lines):

        line_number = index + 1
        line = raw_line.rstrip("\r\n")
        stripped = line.strip()

        if not stripped or stripped.startswith("#"):
            continue

        indent = get_indent(line)

        if skip_indent is not None:

            if indent > skip_indent:
                continue

            skip_indent = None

        if current_block != "normal":

            if indent <= block_indent:
                current_block = "normal"

        if SKIP_BLOCK_RE.match(stripped):

            skip_indent = indent
            continue

        # Screen bloku
        if re.match(
            r"^screen\s+\S+.*:$",
            stripped
        ):
            current_block = "screen"
            block_indent = indent
            continue

        # Menu bloku
        if stripped == "menu:":

            current_block = "menu"
            block_indent = indent
            continue

        # Label bloku
        if re.match(
            r"^label\s+\S+.*:$",
            stripped
        ):

            current_block = "normal"
            block_indent = indent
            continue

        # MENU TEXT
        if current_block == "menu":

            match = MENU_RE.match(line)

            if match:

                item = make_item(
                    relative_path,
                    line_number,
                    "",
                    match.group(2),
                    "menu"
                )

                if item:
                    results.append(item)

                continue

        # SCREEN TEXT
        if current_block == "screen":

            match = SCREEN_TEXT_RE.match(line)

            if match:

                item = make_item(
                    relative_path,
                    line_number,
                    match.group(1),
                    match.group(2),
                    "screen_text"
                )

                if item:
                    results.append(item)

                continue

            match = TRANSLATE_RE.search(line)

            if match:

                item = make_item(
                    relative_path,
                    line_number,
                    "",
                    match.group(1),
                    "ui_text"
                )

                if item:
                    results.append(item)

                continue

            continue

        # TRANSLATE TEXT
        match = TRANSLATE_RE.search(line)

        if match:

            item = make_item(
                relative_path,
                line_number,
                "",
                match.group(1),
                "ui_text"
            )

            if item:
                results.append(item)

            continue

        # KOD SƏTRLƏRİNİ ÖTÜR
        if is_code_like(stripped):
            continue

        # DIALOGUE / NARRATION
        match = DIALOGUE_RE.match(line)

        if match:

            speaker = match.group(1) or ""

            if speaker.lower() in INVALID_SPEAKERS:
                continue

            text = match.group(3)

            item_type = (
                "dialogue" if speaker
                else "narration"
            )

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

    all_items = []
    seen = set()

    if not os.path.isdir(input_folder):

        raise Exception(
            "Giriş qovluğu tapılmadı: "
            + input_folder
        )

    for current_root, dirs, files in os.walk(input_folder):

        dirs[:] = sorted([
            d for d in dirs
            if d.lower() not in SKIP_DIRS
        ])

        for filename in sorted(files):

            if not filename.lower().endswith(".rpy"):
                continue

            file_path = os.path.join(
                current_root,
                filename
            )

            items = analyze_file(
                file_path,
                input_folder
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

    for index, item in enumerate(
        all_items,
        start=1
    ):
        item["id"] = index

    categories = {}

    for item in all_items:

        category = item["category"]

        categories[category] = (
            categories.get(category, 0) + 1
        )

    output = {
        "version": VERSION,
        "total": len(all_items),
        "categories": categories,
        "translations": all_items
    }

    output_directory = os.path.dirname(output_json)

    if output_directory:
        os.makedirs(
            output_directory,
            exist_ok=True
        )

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

    result = analyze_folder(
        sys.argv[1],
        sys.argv[2]
    )

    print("Version:", VERSION)
    print("Tapılan mətn:", result["total"])

    for category, count in result["categories"].items():

        print(
            category + ":",
            count
        )


if __name__ == "__main__":

    try:
        main()

    except Exception:
        traceback.print_exc()
