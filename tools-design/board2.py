#!/usr/bin/env python3
"""Compose one ByDawak all-pages board for a design reference."""
import sys
from PIL import Image, ImageDraw, ImageFont

AR = "/usr/share/fonts/truetype/noto/NotoKufiArabic-Bold.ttf"
AR_R = "/usr/share/fonts/truetype/noto/NotoKufiArabic-Regular.ttf"
LAT = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
LAT_R = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"

key, accent_hex, page_hex, sub_ar, sub_lat, out_path = sys.argv[1:7]
accent = tuple(int(accent_hex[i:i+2], 16) for i in (1, 3, 5))
page = tuple(int(page_hex[i:i+2], 16) for i in (1, 3, 5))

names = ["1-till", "2-medicines", "3-invoice", "4-customers", "5-report", "6-settings"]
labels = ["الفاتورة والكاشير", "الأدوية", "الفاتورة المحفوظة", "العملاء", "تقرير المبيعات", "الإعدادات"]

FW, FH = 720, 1480
M = 70
GX, GY = 56, 64
LABEL_H = 74
COLS, ROWS = 3, 2
HEAD_H = 300
FOOT_H = 130
W = M*2 + COLS*FW + (COLS-1)*GX
H = HEAD_H + ROWS*(FH+LABEL_H) + (ROWS-1)*GY + FOOT_H + 40

INK = (0, 0, 0)
SOFT = (110, 116, 122)
WHITE = (255, 255, 255)

board = Image.new("RGB", (W, H), page)
d = ImageDraw.Draw(board)

d.text((M, 74), "ByDawak", font=ImageFont.truetype(LAT, 96), fill=INK)
d.text((W-M, 96), "كل شاشات التطبيق", font=ImageFont.truetype(AR, 44), fill=INK,
       anchor="ra", direction="rtl", language="ar")
f_sub = ImageFont.truetype(AR_R, 30)
d.text((W-M, 162), sub_ar, font=f_sub, fill=SOFT, anchor="ra", direction="rtl", language="ar")
w_sub = d.textlength(sub_ar, font=f_sub)
d.text((W-M-w_sub-16, 164), sub_lat, font=ImageFont.truetype(LAT_R, 30), fill=SOFT, anchor="ra")
d.rectangle([M, HEAD_H-40, M+120, HEAD_H-34], fill=accent)

for i, name in enumerate(names):
    r, c = divmod(i, COLS)
    x = M + c*(FW+GX)
    y = HEAD_H + r*(FH+LABEL_H+GY)
    im = Image.open(f"/tmp/frames/{key}/board-{name}.png").convert("RGB").resize((FW, FH), Image.LANCZOS)
    mask = Image.new("L", (FW, FH), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, FW-1, FH-1], radius=34, fill=255)
    board.paste(im, (x, y), mask)
    d.rounded_rectangle([x, y, x+FW-1, y+FH-1], radius=34, outline=(210, 216, 224), width=2)
    bx, by, br = x+34, y+34, 34
    d.ellipse([bx-br, by-br, bx+br, by+br], fill=accent)
    d.text((bx, by-2), str(i+1), font=ImageFont.truetype(LAT, 40), fill=WHITE, anchor="mm")
    d.text((x+FW//2, y+FH+34), labels[i], font=ImageFont.truetype(AR, 38), fill=INK,
           anchor="ma", direction="rtl", language="ar")

fy = H - FOOT_H + 30
d.text((W-M, fy), "25,069 دواء · 8,410 باركود · أرقام غربية · واجهة عربية وأسماء أدوية إنجليزية",
       font=ImageFont.truetype(AR_R, 26), fill=SOFT, anchor="ra", direction="rtl", language="ar")
d.text((M, fy), "ByDawak 1.1.0", font=ImageFont.truetype(LAT_R, 28), fill=SOFT)

board.save(out_path, "PNG")
print("saved", out_path, board.size)
