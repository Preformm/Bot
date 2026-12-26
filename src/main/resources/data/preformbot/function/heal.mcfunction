effect give @s minecraft:instant_health 1 4 true
effect give @s minecraft:saturation 1 10 true
execute as @e[type=minecraft:mannequin,tag=pbbot] run data modify entity @s Health set value 20.0f
