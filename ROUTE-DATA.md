# Route corrections — v0.18.0-alpha2

Audited 2026-09-27 against the public Shortest Path transport and collision dataset at commit `57590582992c32baf7da71b912819244441ae80b`:

https://github.com/Skretzo/shortest-path/blob/57590582992c32baf7da71b912819244441ae80b/src/main/resources/transports/transports.tsv

https://github.com/Skretzo/shortest-path/blob/57590582992c32baf7da71b912819244441ae80b/src/main/resources/collision-map.zip

| Destination | x | y | plane | Scope |
| --- | ---: | ---: | ---: | --- |
| Taverley black-dragon Slayer-area steps | 2880 | 9825 | 1 | Upper landing via steps at 2883,9825,0; default for the active black-dragon assignment |
| Taverley lower black-dragon room | 2841 | 9824 | 0 | Walkable tile by ladder; retains Dusty key / 70 Agility access condition |
| Sophanem Dungeon entrance | 2166 | 4409 | 2 | Ladder landing below temple/bank; approach to the maze, not a specific monster spawn |

Checked all target tiles have a walkable edge in the collision data. A cardinal walking search reaches 2883,9825,0 from the main Taverley ladder landing at 2884,9798,0 without any key/Agility transports. The dataset connects those steps to 2880,9825,1. It also records the Sophanem chain 3315,2796,0 → 2800,5160,0 → 2166,4409,2.

The default targets the entrance-side task area. The lower alternative is available when its access requirements are met. The path depends on the installed Shortest Path version, its settings and character access.

Scabarite assignment grouping and location context:
https://oldschool.runescape.wiki/w/Slayer_task/Scabarites
https://oldschool.runescape.wiki/w/Black_dragon

All coordinates are static factual destinations. No third-party pathfinding code or collision resources are shipped in this archive; RuneLite's existing Shortest Path handoff remains in use. No full path or dungeon traversal was executed in a live client during verification.
