give @s minecraft:bow
give @s minecraft:arrow 64
give @s minecraft:golden_apple 8
scoreboard players set #kit pb 6
execute as @e[type=minecraft:mannequin,tag=pbbot] run function preformbot:gear
tellraw @s {text:"Bow kit ready",color:"aqua"}
