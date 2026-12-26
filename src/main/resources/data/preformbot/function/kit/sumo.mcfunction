function preformbot:armor/me0
scoreboard players set #kit pb 5
execute as @e[type=minecraft:mannequin,tag=pbbot] run function preformbot:gear
tellraw @s {text:"Sumo kit ready",color:"aqua"}
