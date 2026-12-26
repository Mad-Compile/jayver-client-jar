#!/usr/bin/env python3
"""Build Jayver Client's bespoke monochrome duotone icon pack.

Reads master 24x24 SVGs from tools/icons/svg/<id>.svg and exports:
  - <id>.png         (120x120 RGBA, HiDPI 2x)
  - <id>_1x.png      (60x60 RGBA, standard 1x)
  - <id>.png.mcmeta  ({"texture":{"blur":true,"clamp":true}})
  - <id>_1x.png.mcmeta

Into:
  fabric-26.3/src/main/resources/assets/jayver/textures/gui/icons/

Usage:
  python3 tools/icons/build_icons.py
  python3 tools/icons/build_icons.py --preview
"""

from __future__ import annotations

import argparse
import html
import io
import json
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
SVG_DIR = ROOT / "tools" / "icons" / "svg"
OUT_DIR = ROOT / "fabric-26.3" / "src" / "main" / "resources" / "assets" / "jayver" / "textures" / "gui" / "icons"
PREVIEW_HTML = ROOT / "tools" / "icons" / "preview.html"

MODULE_IDS = [
    "fullbright",
    "time_changer",
    "weather_changer",
    "smooth_zoom",
    "toggle_sprint",
    "toggle_sneak",
    "snaplook",
    "freelook",
    "custom_crosshair",
    "custom_hitboxes",
    "hit_color",
    "viewmodel_tweak",
    "no_hurt_cam",
    "low_fire",
    "dynamic_fov",
    "chat_tab_qol",
    "particle_multiplier",
    "visual_clarity",
    "fps_boost",
    "entity_culling",
    "render_optimizer",
    "fps_stabilizer",
    "block_overlay",
    "damage_vignette",
    "bow_indicator",
    "motion_blur",
    "chunk_overlay",
    "clean_screen",
    "auto_gg",
    "quick_chat_macros",
    "waypoints",
    "screenshot_plus",
]

HUD_IDS = [
    "fps",
    "frame_time",
    "coords",
    "direction",
    "clock",
    "ping",
    "armor",
    "pvp_items",
    "keystrokes",
    "cps",
    "combo",
    "reach",
    "target_hud",
    "effects",
    "cooldowns",
]

ALL_IDS = MODULE_IDS + HUD_IDS
MCMETA_TEXT = '{"texture":{"blur":true,"clamp":true}}\n'
SUPERSAMPLE_PX = 240
SIZES = (("", 120), ("_1x", 60))


def normalize_pure_white(img: Image.Image) -> Image.Image:
    """Force RGB=(255,255,255) on all visible pixels so tinting has zero dark fringes."""
    rgba = img.convert("RGBA")
    alpha = rgba.getchannel("A")
    white = Image.new("RGB", rgba.size, (255, 255, 255))
    out = white.convert("RGBA")
    out.putalpha(alpha)
    return out


def render_svgs_with_playwright(ids: list[str]) -> dict[str, Image.Image]:
    from playwright.sync_api import sync_playwright

    rendered: dict[str, Image.Image] = {}
    with sync_playwright() as p:
        browser = p.chromium.launch()
        try:
            page = browser.new_page(
                viewport={"width": SUPERSAMPLE_PX, "height": SUPERSAMPLE_PX},
                device_scale_factor=1,
            )
            for icon_id in ids:
                svg_path = SVG_DIR / f"{icon_id}.svg"
                svg_markup = svg_path.read_text(encoding="utf-8")
                doc = (
                    "<!doctype html><html><head><style>"
                    f"html,body{{margin:0;padding:0;width:{SUPERSAMPLE_PX}px;height:{SUPERSAMPLE_PX}px;"
                    "background:transparent;overflow:hidden;}"
                    f"svg{{display:block;width:{SUPERSAMPLE_PX}px;height:{SUPERSAMPLE_PX}px;}}"
                    "</style></head><body>"
                    f"{svg_markup}"
                    "</body></html>"
                )
                page.set_content(doc, wait_until="load")
                raw = page.screenshot(omit_background=True, type="png")
                rendered[icon_id] = Image.open(io.BytesIO(raw)).convert("RGBA")
        finally:
            browser.close()
    return rendered


def render_svgs_with_cairosvg(ids: list[str]) -> dict[str, Image.Image]:
    import cairosvg

    rendered: dict[str, Image.Image] = {}
    for icon_id in ids:
        svg_path = SVG_DIR / f"{icon_id}.svg"
        raw = cairosvg.svg2png(
            url=str(svg_path),
            output_width=SUPERSAMPLE_PX,
            output_height=SUPERSAMPLE_PX,
        )
        rendered[icon_id] = Image.open(io.BytesIO(raw)).convert("RGBA")
    return rendered


def render_all(ids: list[str]) -> dict[str, Image.Image]:
    try:
        import cairosvg  # noqa: F401
    except Exception:
        return render_svgs_with_playwright(ids)
    return render_svgs_with_cairosvg(ids)


def write_preview_html(preview_path: Path) -> None:
    def card(icon_id: str, group: str) -> str:
        src = f"../../fabric-26.3/src/main/resources/assets/jayver/textures/gui/icons/{icon_id}.png"
        esc = html.escape(icon_id)
        return (
            f'<div class="card">'
            f'  <div class="meta"><span class="name">{esc}</span><span class="tag">{group}</span></div>'
            f'  <div class="row">'
            f'    <div class="cell"><img src="{src}" width="64" height="64" class="on" alt="{esc}"><span>64 on</span></div>'
            f'    <div class="cell"><img src="{src}" width="64" height="64" class="off" alt="{esc}"><span>64 off</span></div>'
            f'    <div class="cell"><img src="{src}" width="32" height="32" class="on" alt="{esc}"><span>32 on</span></div>'
            f'    <div class="cell"><img src="{src}" width="32" height="32" class="off" alt="{esc}"><span>32 off</span></div>'
            f'  </div>'
            f'</div>'
        )

    mod_cards = "\n".join(card(i, "MOD") for i in MODULE_IDS)
    hud_cards = "\n".join(card(i, "HUD") for i in HUD_IDS)

    page = f"""<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<title>Jayver Client — Icon Pack Contact Sheet (33 Icons)</title>
<style>
  :root {{
    color-scheme: dark;
    font-family: Inter, -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif;
  }}
  body {{
    margin: 0;
    padding: 28px 32px;
    background: #090A0D;
    color: #F4F6FA;
  }}
  h1 {{
    margin: 0 0 6px;
    font-size: 20px;
    font-weight: 600;
    letter-spacing: -0.02em;
  }}
  .sub {{
    margin: 0 0 24px;
    color: #8A919E;
    font-size: 13px;
  }}
  h2 {{
    margin: 24px 0 12px;
    font-size: 12px;
    font-weight: 600;
    letter-spacing: 0.08em;
    text-transform: uppercase;
    color: #7D8594;
  }}
  .grid {{
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
    gap: 12px;
  }}
  .card {{
    background: #111216;
    border: 1px solid rgba(255, 255, 255, 0.08);
    border-radius: 10px;
    padding: 12px 14px;
  }}
  .meta {{
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 10px;
  }}
  .name {{
    font-size: 12px;
    font-weight: 600;
    color: #E8ECF4;
    font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  }}
  .tag {{
    font-size: 10px;
    color: #7D8594;
    border: 1px solid rgba(255, 255, 255, 0.09);
    border-radius: 4px;
    padding: 1px 5px;
  }}
  .row {{
    display: grid;
    grid-template-columns: repeat(4, 1fr);
    gap: 6px;
    align-items: end;
  }}
  .cell {{
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: flex-end;
    gap: 6px;
    min-height: 82px;
    background: #16181F;
    border: 1px solid rgba(255, 255, 255, 0.05);
    border-radius: 7px;
    padding: 8px 4px 6px;
  }}
  .cell img {{
    display: block;
    image-rendering: auto;
  }}
  .cell img.on {{
    opacity: 1.0;
  }}
  .cell img.off {{
    opacity: 0.45;
  }}
  .cell span {{
    font-size: 9px;
    color: #6B7280;
    font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  }}
</style>
</head>
<body>
  <h1>Jayver Client — Bespoke Monochrome Duotone Icons</h1>
  <p class="sub">33 icons (18 modules + 15 HUD widgets) · 120×120 HiDPI PNG · Enabled (100%) vs Disabled (45%) on #111216 obsidian cards</p>
  <h2>Modules (18)</h2>
  <div class="grid">{mod_cards}</div>
  <h2>HUD Widgets (15)</h2>
  <div class="grid">{hud_cards}</div>
</body>
</html>
"""
    preview_path.write_text(page, encoding="utf-8")


def verify_outputs() -> None:
    expected_files: set[str] = set()
    failures: list[str] = []

    for icon_id in ALL_IDS:
        for suffix, dim in SIZES:
            png_name = f"{icon_id}{suffix}.png"
            meta_name = f"{png_name}.mcmeta"
            expected_files.add(png_name)
            expected_files.add(meta_name)

            png_path = OUT_DIR / png_name
            meta_path = OUT_DIR / meta_name
            if not png_path.exists():
                failures.append(f"missing {png_name}")
                continue
            if not meta_path.exists():
                failures.append(f"missing {meta_name}")
            else:
                meta_obj = json.loads(meta_path.read_text(encoding="utf-8"))
                if meta_obj != {"texture": {"blur": True, "clamp": True}}:
                    failures.append(f"bad mcmeta content in {meta_name}: {meta_obj}")

            with Image.open(png_path) as im:
                if im.mode != "RGBA":
                    failures.append(f"{png_name}: mode={im.mode}, expected RGBA")
                if im.size != (dim, dim):
                    failures.append(f"{png_name}: size={im.size}, expected {(dim, dim)}")
                alpha_hist = im.getchannel("A").histogram()
                non_zero = sum(alpha_hist[1:])
                total = dim * dim
                max_a = max((i for i, v in enumerate(alpha_hist) if v > 0), default=0)
                if max_a < 240:
                    failures.append(f"{png_name}: max alpha too low ({max_a})")
                if non_zero / total < 0.05:
                    failures.append(f"{png_name}: suspiciously empty ({non_zero}/{total})")
                # Ensure all non-transparent pixels are pure white RGB.
                raw = im.tobytes()
                for idx in range(0, len(raw), 4):
                    if raw[idx + 3] > 0 and (raw[idx] != 255 or raw[idx + 1] != 255 or raw[idx + 2] != 255):
                        failures.append(f"{png_name}: non-white pixel {(raw[idx], raw[idx+1], raw[idx+2])} at a={raw[idx+3]}")
                        break

    actual_files = {p.name for p in OUT_DIR.iterdir() if p.is_file()}
    extra = sorted(actual_files - expected_files)
    if extra:
        failures.append(f"unexpected extra files in {OUT_DIR}: {extra}")
    expected_count = len(ALL_IDS) * 4
    if len(actual_files) != expected_count:
        failures.append(f"expected {expected_count} files in {OUT_DIR}, found {len(actual_files)}")

    if failures:
        for f in failures:
            print(f"FAIL: {f}", file=sys.stderr)
        sys.exit(1)

    print(f"OK: verified {len(ALL_IDS)} icons ({len(actual_files)} files) in {OUT_DIR}")


def main() -> None:
    parser = argparse.ArgumentParser(description="Export Jayver Client monochrome duotone icons.")
    parser.add_argument("--preview", action="store_true", help="Also generate tools/icons/preview.html")
    args = parser.parse_args()

    missing_svgs = [i for i in ALL_IDS if not (SVG_DIR / f"{i}.svg").exists()]
    if missing_svgs:
        print(f"Missing SVGs: {missing_svgs}", file=sys.stderr)
        sys.exit(1)

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    rendered = render_all(ALL_IDS)

    for icon_id in ALL_IDS:
        hi = rendered[icon_id]
        for suffix, dim in SIZES:
            resized = hi.resize((dim, dim), Image.Resampling.LANCZOS)
            pure = normalize_pure_white(resized)
            png_path = OUT_DIR / f"{icon_id}{suffix}.png"
            pure.save(png_path, format="PNG", optimize=True)
            (OUT_DIR / f"{icon_id}{suffix}.png.mcmeta").write_text(MCMETA_TEXT, encoding="utf-8")

    verify_outputs()

    if args.preview:
        write_preview_html(PREVIEW_HTML)
        print(f"OK: wrote preview sheet to {PREVIEW_HTML}")


if __name__ == "__main__":
    main()
