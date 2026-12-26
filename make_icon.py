from PIL import Image, ImageDraw

im = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
d = ImageDraw.Draw(im)
d.polygon([(128, 8), (236, 48), (220, 170), (128, 248), (36, 170), (20, 48)], fill="#17243a", outline="#58d5e8", width=10)
d.line([(76, 126), (114, 166), (184, 86)], fill="#ff9b42", width=24, joint="curve")
im.save("icon.ico", sizes=[(16, 16), (32, 32), (48, 48), (256, 256)])
