# Charnet artwork

Everything the app draws lives here. All paths are relative to the project folder.

## Pet and room
- `cat.png` — the cat (room, focus screen, Cat Dash, Pong ball face).
- `background.png` — default room wallpaper (also the Cat Dash backdrop).
- `notebook.jpg` — "Lined Paper Wall" wallpaper and the notebook screen backdrop.

## Room decorations — `shop/` (movable and resizable in the room)
`frameblack` `frameblue` `framegreen` `framemauve` `frameorange` `bug` `teddy` `chidori`
and `satosugudoodle` (the 7-day streak gift). Transparent margins are ignored, so a sprite can sit
on a canvas of any size.

## Cat accessories — `shop/catacessories/`
Every accessory is a full-size overlay on the **same canvas as `cat.png`** (2064 x 2752), so they
line up automatically when stacked. Draw order: wings (`wingblue` `wingpurple` `wingred`) and the
back of the cape (`capevamp`) go **behind** the cat; everything else goes in front.
Items that share a slot replace each other (wings, hats, eyewear, neckwear).

`beard` `bow` `bowtie` `boyscout` `capebase` `capevamp` `crown` `gentleman` `gojo` `halo` `horns`
`piercings` `pirate` `santahat` `scarf` `smart` `teeth` `tux` `wingblue` `wingpurple` `wingred`

## Flag game — `flags/`
See `flags/README.md`. File names become the country names.

To add a new shop item, put the PNG in the matching folder and add one `ShopItem(...)` line in
`src/main/kotlin/charnet/Model.kt`.
