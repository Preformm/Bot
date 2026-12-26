give @s minecraft:mace
give @s minecraft:wind_charge 32
give @s minecraft:golden_apple 8
scoreboard players set #kit pb 2
execute as @e[type=minecraft:mannequin,tag=pbbot] run function preformbot:gear
tellraw @s {text:"Mace kit ready",color:"aqua"}
