give @s minecraft:diamond_sword
give @s minecraft:golden_apple 8
scoreboard players set #kit pb 1
execute as @e[type=minecraft:mannequin,tag=pbbot] run function preformbot:gear
tellraw @s {text:"Sword kit ready",color:"aqua"}
