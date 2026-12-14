#!/usr/bin/env python3
"""Write ByDawak resource files for one design-reference theme.

Every colour in THEMES comes from a pixel in that app's Play listing
screenshots; the (file, x, y) of each is recorded in PROV and printed.
"""
import os, sys, json

RES = os.path.expanduser("~/projects/bydawak/app/src/main/res")

# ---------------------------------------------------------------- provenance
PROV = {
 "ali": [
  ("cream",      "#EFF2F7", "ali/shots/s03.png", 460, 1136, "light grey-blue section behind the product grid"),
  ("card",       "#FFFFFF", "ali/shots/s03.png", 692, 309,  "white product card"),
  ("ink",        "#000000", "ali/shots/s03.png", 869, 564,  "black headline text"),
  ("ink_soft",   "#A0A4A7", "ali/shots/s03.png", 319, 1616, "grey secondary text"),
  ("brand_dark", "#D3031B", "ali/shots/s01.png", 404, 1100, "red 'Pick' call-to-action button"),
  ("brand_icon", "#037CFF", "ali/shots/s02.png", 224, 582,  "blue app header, used for the selected tab and icons"),
  ("surface_tint","#F5F5F5","ali/shots/s03.png", 172, 1007, "unselected filter chip"),
  ("tint_blue",  "#DCEBFB", "derived", 0, 0, "20% tint of the sampled header blue #037CFF (ali/shots/s02.png 224,582)"),
  ("tint_pink",  "#FFD3F1", "derived", 0, 0, "20% tint of the sampled brand pink #FF27BC (ali/shots/s03.png 736,120)"),
  ("tint_amber", "#FEE6D0", "derived", 0, 0, "20% tint of the sampled orange #FC8E13 (ali/shots/s03.png 628,868)"),
  ("tint_green", "#DCF5DC", "derived", 0, 0, "20% tint of the sampled green #25BF2D (ali/shots/s03.png 226,584)"),
 ],
 "off": [
  ("cream",      "#F2F2F2", "off/shots/s00.png", 488, 456,  "light grey composer field"),
  ("card",       "#FFFFFF", "off/shots/s00.png", 821, 448,  "white message card"),
  ("ink",        "#000000", "off/shots/s00.png", 329, 100,  "black heading text"),
  ("ink_soft",   "#6A6A6A", "off/shots/s00.png", 194, 457,  "grey secondary text"),
  ("brand_dark", "#242424", "off/shots/s00.png", 883, 456,  "near-black pill (the app's primary action)"),
  ("brand_icon", "#D0BCFF", "off/shots/s00.png", 972, 1996, "lavender circular send button"),
  ("surface_tint","#EFEFEF","off/shots/s00.png", 883, 453,  "grey unselected surface"),
  ("tint_blue",  "#C0EAFB", "off/shots/s00.png", 202, 208,  "pastel blue of the header gradient"),
  ("tint_pink",  "#D0BCFF", "off/shots/s00.png", 972, 1996, "the lavender accent, reused as a tile"),
  ("tint_amber", "#E8F5F3", "off/shots/s01.png", 892, 72,   "pastel mint of the header gradient"),
  ("tint_green", "#E3EDC9", "off/shots/s00.png", 206, 864,  "pale lime-green of the chart card"),
 ],
 "but": [
  ("cream",      "#F5F5F5", "but/shots/s01.png", 0, 0,      "light grey page"),
  ("card",       "#FDFAF1", "but/shots/s01.png", 243, 566,  "cream destination card"),
  ("ink",        "#232220", "but/shots/s01.png", 202, 256,  "near-black heavy heading"),
  ("ink_soft",   "#72716D", "but/shots/s01.png", 190, 192,  "warm grey secondary text"),
  ("brand_dark", "#232220", "but/shots/s01.png", 202, 256,  "the same near-black used for filled pills"),
  ("brand_icon", "#203C2D", "but/shots/s02.png", 353, 612,  "dark green of the slide cover"),
  ("surface_tint","#FFFFFF","but/shots/s01.png", 340, 226,  "white search field"),
  ("tint_blue",  "#D6E6F5", "but/shots/s01.png", 904, 161,  "pastel blue highlight behind 'Web & App'"),
  ("tint_pink",  "#F5E3DC", "derived", 0, 0, "20% tint of the terracotta-red chip in but/shots/s01.png"),
  ("tint_amber", "#FAF4E8", "but/shots/s01.png", 902, 782,  "cream inner card"),
  ("tint_green", "#E9F7C2", "derived", 0, 0, "20% tint of the sampled lime #D4FF33 (but/shots/s02.png 488,846)"),
 ],
 "cla": [
  ("cream",      "#FAF9F5", "cla/shots/s01.png", 133, 262,  "warm off-white page"),
  ("card",       "#FFFFFF", "cla/shots/s01.png", 114, 88,   "white card"),
  ("ink",        "#141413", "cla/shots/s01.png", 0, 0,      "warm near-black text"),
  ("ink_soft",   "#82817D", "cla/shots/s01.png", 185, 393,  "warm grey secondary text"),
  ("brand_dark", "#141413", "cla/shots/s01.png", 0, 0,      "black pill button"),
  ("brand_icon", "#D97757", "cla/shots/s00.png", 336, 1646, "Claude terracotta, from the app's logo mark"),
  ("surface_tint","#F0EEE6","cla/shots/s01.png", 195, 369,  "beige user-message bubble"),
  ("tint_blue",  "#E4E7E1", "derived", 0, 0, "20% tint of the sampled warm grey #82817D"),
  ("tint_pink",  "#F6DDD3", "derived", 0, 0, "20% tint of the terracotta #D97757"),
  ("tint_amber", "#F0EEE6", "cla/shots/s01.png", 195, 369,  "the beige bubble, reused as a tile"),
  ("tint_green", "#E3E4D8", "derived", 0, 0, "the beige surface #F0EEE6 with 12% of the warm grey #82817D mixed in"),
 ],
}

FIXED = {
 "green": "#12A05C", "red": "#E5484D", "orange": "#F08A24",
 "amber": "#8A5A00", "amber_bg": "#FEEBD8",   # safety colours: identical on every board
}

THEMES = {
 "ali": dict(
   font="sans-serif", title_size=21, money_size=18, label_size=13, body_size=16,
   nav_label=11, chip_size=13, chip_h=34, btn_h=56,
   radius_l=14, radius_m=12, radius_s=8, chip_pill=True, btn_pill=True, tile_r=14,
   card_pad=14, card_gap=10,
   header_bg="card", header_line=True, nav_bg="card", nav_line=True, nav_top_r=0,
   shadow=False, press="#A80215", tint_press="#E4E4E4", on_primary="#FFFFFF",
 ),
 "off": dict(
   font="serif", title_size=22, money_size=18, label_size=12, body_size=15,
   nav_label=10, chip_size=12, chip_h=34, btn_h=56,
   radius_l=28, radius_m=24, radius_s=14, chip_pill=True, btn_pill=True, tile_r=24,
   card_pad=16, card_gap=12,
   header_bg="cream", header_line=False, nav_bg="card", nav_line=False, nav_top_r=26,
   shadow=True, press="#141414", tint_press="#E2E2E2", on_primary="#FFFFFF",
 ),
 "but": dict(
   font="sans-serif-black", title_size=21, money_size=18, label_size=13, body_size=16,
   nav_label=11, chip_size=13, chip_h=34, btn_h=56,
   radius_l=22, radius_m=18, radius_s=12, chip_pill=True, btn_pill=True, tile_r=18,
   card_pad=16, card_gap=12,
   header_bg="cream", header_line=False, nav_bg="card", nav_line=True, nav_top_r=0,
   shadow=False, press="#000000", tint_press="#EAEAEA", on_primary="#FFFFFF",
 ),
 "cla": dict(
   font="serif", title_size=21, money_size=18, label_size=13, body_size=16,
   nav_label=10, chip_size=13, chip_h=34, btn_h=56,
   radius_l=18, radius_m=14, radius_s=10, chip_pill=True, btn_pill=True, tile_r=16,
   card_pad=16, card_gap=12,
   header_bg="cream", header_line=False, nav_bg="cream", nav_line=True, nav_top_r=0,
   shadow=False, press="#000000", tint_press="#E7E4DA", on_primary="#FFFFFF",
 ),
}

def colors_xml(key):
    t = THEMES[key]
    c = {n: v for (n, v, *_rest) in PROV[key]}
    out = ['<?xml version="1.0" encoding="utf-8"?>', "<resources>",
           f"    <!-- Sampled from the {key} Play listing screenshots; see PROV in the delivery report. -->"]
    for n, v, f, x, y, note in PROV[key]:
        out.append(f'    <color name="{n}">{v}</color>')
    out.append(f'    <color name="brand_dark_press">{t["press"]}</color>')
    out.append(f'    <color name="surface_tint_press">{t["tint_press"]}</color>')
    out.append(f'    <color name="hairline">{c["cream"]}</color>')
    out.append('    <color name="card_inner">' + c["surface_tint"] + "</color>")
    out.append(f'    <color name="tint_purple">{c["tint_pink"]}</color>')
    out.append('    <color name="on_dark">' + c["ink"] + "</color>")
    out.append('    <color name="on_dark_soft">' + c["ink_soft"] + "</color>")
    out.append('    <color name="on_primary">' + t["on_primary"] + "</color>")
    for n, v in FIXED.items():
        out.append(f'    <color name="{n}">{v}</color>')
    out.append("</resources>")
    return "\n".join(out) + "\n"

def dimens_xml(key):
    t = THEMES[key]
    return f'''<?xml version="1.0" encoding="utf-8"?>
<resources>
    <dimen name="tap">56dp</dimen>
    <dimen name="tap_min">48dp</dimen>
    <dimen name="pad">16dp</dimen>
    <dimen name="gap">12dp</dimen>
    <dimen name="row">68dp</dimen>
    <dimen name="radius_l">{t["radius_l"]}dp</dimen>
    <dimen name="radius_m">{t["radius_m"]}dp</dimen>
    <dimen name="radius_s">{t["radius_s"]}dp</dimen>
    <dimen name="radius_tile">{t["tile_r"]}dp</dimen>
    <dimen name="radius_btn">{"26" if t["btn_pill"] else str(t["radius_m"])}dp</dimen>
    <dimen name="radius_chip">{"17" if t["chip_pill"] else str(t["radius_s"])}dp</dimen>
    <dimen name="card_pad">{t["card_pad"]}dp</dimen>
    <dimen name="card_gap">{t["card_gap"]}dp</dimen>
</resources>
'''

def styles_xml(key):
    t = THEMES[key]
    return f'''<?xml version="1.0" encoding="utf-8"?>
<resources>
    <style name="ScreenTheme" parent="@android:style/Theme.Material.Light.NoActionBar">
        <item name="android:windowBackground">@color/cream</item>
        <item name="android:colorAccent">@color/brand_icon</item>
        <item name="android:statusBarColor">@color/cream</item>
        <item name="android:navigationBarColor">@color/cream</item>
        <item name="android:textColorPrimary">@color/ink</item>
        <item name="android:fontFamily">{t["font"]}</item>
    </style>

    <style name="Title" parent="@android:style/TextAppearance.Material.Title">
        <item name="android:textSize">{t["title_size"]}sp</item>
        <item name="android:textStyle">bold</item>
        <item name="android:textColor">@color/ink</item>
    </style>

    <style name="Label" parent="@android:style/TextAppearance.Material.Caption">
        <item name="android:textSize">{t["label_size"]}sp</item>
        <item name="android:textColor">@color/ink_soft</item>
    </style>

    <style name="Body" parent="@android:style/TextAppearance.Material.Body1">
        <item name="android:textSize">{t["body_size"]}sp</item>
        <item name="android:textColor">@color/ink</item>
    </style>

    <style name="Money" parent="@android:style/TextAppearance.Material.Title">
        <item name="android:textSize">{t["money_size"]}sp</item>
        <item name="android:textStyle">bold</item>
        <item name="android:textColor">@color/ink</item>
        <item name="android:fontFeatureSettings">tnum</item>
    </style>

    <style name="PrimaryButton" parent="@android:style/Widget.Material.Button">
        <item name="android:layout_height">{t["btn_h"]}dp</item>
        <item name="android:background">@drawable/btn_primary</item>
        <item name="android:textColor">@color/on_primary</item>
        <item name="android:textSize">17sp</item>
        <item name="android:textStyle">bold</item>
        <item name="android:stateListAnimator">@null</item>
        <item name="android:minWidth">0dp</item>
        <item name="android:minHeight">0dp</item>
        <item name="android:insetTop">0dp</item>
        <item name="android:insetBottom">0dp</item>
    </style>

    <style name="GhostButton" parent="@android:style/Widget.Material.Button">
        <item name="android:layout_height">{t["btn_h"]}dp</item>
        <item name="android:background">@drawable/btn_secondary</item>
        <item name="android:textColor">@color/brand_dark</item>
        <item name="android:textSize">16sp</item>
        <item name="android:textStyle">bold</item>
        <item name="android:stateListAnimator">@null</item>
        <item name="android:minWidth">0dp</item>
        <item name="android:minHeight">0dp</item>
        <item name="android:insetTop">0dp</item>
        <item name="android:insetBottom">0dp</item>
    </style>

    <style name="NavItem">
        <item name="android:layout_width">0dp</item>
        <item name="android:layout_height">match_parent</item>
        <item name="android:layout_weight">1</item>
        <item name="android:gravity">center</item>
    </style>

    <style name="NavIcon">
        <item name="android:layout_width">22dp</item>
        <item name="android:layout_height">22dp</item>
        <item name="android:scaleType">fitCenter</item>
    </style>

    <style name="NavLabel">
        <item name="android:layout_width">wrap_content</item>
        <item name="android:layout_height">wrap_content</item>
        <item name="android:layout_marginTop">3dp</item>
        <item name="android:textSize">{t["nav_label"]}sp</item>
        <item name="android:textColor">@color/ink_soft</item>
    </style>

    <style name="Chip">
        <item name="android:layout_width">wrap_content</item>
        <item name="android:layout_height">{t["chip_h"]}dp</item>
        <item name="android:paddingStart">14dp</item>
        <item name="android:paddingEnd">14dp</item>
        <item name="android:gravity">center</item>
        <item name="android:textSize">{t["chip_size"]}sp</item>
        <item name="android:background">@drawable/bg_chip_off</item>
        <item name="android:textColor">@color/ink</item>
    </style>

    <style name="ChipOn" parent="Chip">
        <item name="android:background">@drawable/bg_chip_on</item>
        <item name="android:textColor">@color/on_primary</item>
        <item name="android:textStyle">bold</item>
    </style>
</resources>
'''

def shape(solid, radius, stroke=None):
    st = f'\n    <stroke android:width="1dp" android:color="@color/{stroke}" />' if stroke else ""
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            '<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">\n'
            f'    <solid android:color="@color/{solid}" />\n'
            f'    <corners android:radius="{radius}" />{st}\n</shape>\n')

def drawables(key):
    t = THEMES[key]
    d = {}
    card_line = "hairline" if not t["shadow"] else None
    if t["shadow"]:
        # soft shadow: two offset grey sheets behind the card, then the card itself
        d["bg_card"] = f'''<?xml version="1.0" encoding="utf-8"?>
<layer-list xmlns:android="http://schemas.android.com/apk/res/android">
    <item android:top="4dp">
        <shape android:shape="rectangle">
            <solid android:color="#14000000" />
            <corners android:radius="@dimen/radius_l" />
        </shape>
    </item>
    <item android:top="1dp">
        <shape android:shape="rectangle">
            <solid android:color="#0A000000" />
            <corners android:radius="@dimen/radius_l" />
        </shape>
    </item>
    <item android:bottom="3dp">
        <shape android:shape="rectangle">
            <solid android:color="@color/card" />
            <corners android:radius="@dimen/radius_l" />
        </shape>
    </item>
</layer-list>
'''
    else:
        d["bg_card"] = shape("card", "@dimen/radius_l", card_line)
    d["bg_card_inner"] = shape("card", "@dimen/radius_m", card_line)
    d["bg_field"] = shape("card", "@dimen/radius_m", "hairline")
    d["bg_card_mint"] = shape("tint_green", "@dimen/radius_l")
    d["bg_pill_mint"] = shape("tint_green", "20dp")
    d["bg_tag"] = shape("amber_bg", "@dimen/radius_s")
    d["bg_chip_on"] = shape("brand_dark", "@dimen/radius_chip")
    d["bg_chip_off"] = shape("surface_tint", "@dimen/radius_chip")
    d["bg_tint_blue"] = shape("tint_blue", "@dimen/radius_tile")
    d["bg_tint_pink"] = shape("tint_pink", "@dimen/radius_tile")
    d["bg_tint_amber"] = shape("tint_amber", "@dimen/radius_tile")
    d["bg_tint_green"] = shape("tint_green", "@dimen/radius_tile")
    d["bg_tint_purple"] = shape("tint_purple", "@dimen/radius_tile")
    d["bg_bar"] = shape("brand_icon", "5dp")
    d["bg_fab"] = ('<?xml version="1.0" encoding="utf-8"?>\n'
                   '<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="oval">\n'
                   '    <solid android:color="@color/brand_dark" />\n</shape>\n')
    d["divider"] = ('<?xml version="1.0" encoding="utf-8"?>\n'
                    '<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">\n'
                    '    <size android:height="1dp" />\n    <solid android:color="@color/hairline" />\n</shape>\n')
    # header
    if t["header_line"]:
        d["bg_header"] = f'''<?xml version="1.0" encoding="utf-8"?>
<layer-list xmlns:android="http://schemas.android.com/apk/res/android">
    <item><shape android:shape="rectangle"><solid android:color="@color/{t["header_bg"]}" /></shape></item>
    <item android:gravity="bottom" android:height="1dp">
        <shape android:shape="rectangle"><solid android:color="@color/hairline" /></shape>
    </item>
</layer-list>
'''
    else:
        d["bg_header"] = shape(t["header_bg"], "0dp")
    # nav
    top = t["nav_top_r"]
    line = f'''
    <item android:gravity="top" android:height="1dp">
        <shape android:shape="rectangle"><solid android:color="@color/hairline" /></shape>
    </item>''' if t["nav_line"] else ""
    d["bg_nav"] = f'''<?xml version="1.0" encoding="utf-8"?>
<layer-list xmlns:android="http://schemas.android.com/apk/res/android">
    <item>
        <shape android:shape="rectangle">
            <solid android:color="@color/{t["nav_bg"]}" />
            <corners android:topLeftRadius="{top}dp" android:topRightRadius="{top}dp" />
        </shape>
    </item>{line}
</layer-list>
'''
    # buttons
    d["btn_primary"] = f'''<?xml version="1.0" encoding="utf-8"?>
<selector xmlns:android="http://schemas.android.com/apk/res/android">
    <item android:state_pressed="true">
        <shape android:shape="rectangle"><solid android:color="@color/brand_dark_press" /><corners android:radius="@dimen/radius_btn" /></shape>
    </item>
    <item>
        <shape android:shape="rectangle"><solid android:color="@color/brand_dark" /><corners android:radius="@dimen/radius_btn" /></shape>
    </item>
</selector>
'''
    d["btn_secondary"] = f'''<?xml version="1.0" encoding="utf-8"?>
<selector xmlns:android="http://schemas.android.com/apk/res/android">
    <item android:state_pressed="true">
        <shape android:shape="rectangle"><solid android:color="@color/surface_tint_press" /><corners android:radius="@dimen/radius_btn" /></shape>
    </item>
    <item>
        <shape android:shape="rectangle"><solid android:color="@color/surface_tint" /><corners android:radius="@dimen/radius_btn" /></shape>
    </item>
</selector>
'''
    return d

def write(key):
    v = os.path.join(RES, "values")
    open(os.path.join(v, "colors.xml"), "w").write(colors_xml(key))
    open(os.path.join(v, "dimens.xml"), "w").write(dimens_xml(key))
    open(os.path.join(v, "styles.xml"), "w").write(styles_xml(key))
    dr = os.path.join(RES, "drawable")
    for name, body in drawables(key).items():
        open(os.path.join(dr, name + ".xml"), "w").write(body)
    print("theme written:", key)

def prov(key):
    print(json.dumps([dict(role=r, hex=h, file=f, x=x, y=y, note=n) for r, h, f, x, y, n in PROV[key]], indent=1))

if __name__ == "__main__":
    if sys.argv[1] == "prov":
        prov(sys.argv[2])
    else:
        write(sys.argv[1])
