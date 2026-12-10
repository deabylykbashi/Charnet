# Flag pictures for the Flag Guesser

Drop flag images in this folder (PNG, JPG, WEBP, GIF or BMP).

- The **file name is the country name**: `south_korea.png` becomes "South Korea",
  `ivory-coast.jpg` becomes "Ivory Coast".
- Once this folder contains at least one picture, the game uses **only these pictures**
  (the colour hints are worked out from each image automatically).
  With no pictures here, the game falls back to the built-in drawn flags.
- Optional: create `names.txt` in this folder to set exact names and extra accepted answers,
  one line per flag, `file = Display name | alias | alias`:

```
usa.png = United States | USA | America
uk.png = United Kingdom | UK | Britain
ivory_coast.png = Ivory Coast | Côte d'Ivoire
```
