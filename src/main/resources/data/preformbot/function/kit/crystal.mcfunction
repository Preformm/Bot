give @s minecraft:diamond_sword
give @s minecraft:end_crystal 64
give @s minecraft:obsidian 64
give @s minecraft:totem_of_undying
give @s minecraft:totem_of_undying
give @s minecraft:golden_apple 16
scoreboard players set #kit pb 3
execute as @e[type=minecraft:mannequin,tag=pbbot] run function preformbot:gear
tellraw @s {text:"Crystal kit ready",color:"aqua"}
