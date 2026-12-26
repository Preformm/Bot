give @s minecraft:diamond_sword
give @s minecraft:splash_potion[minecraft:potion_contents={potion:"minecraft:strong_healing"}]
give @s minecraft:splash_potion[minecraft:potion_contents={potion:"minecraft:strong_healing"}]
give @s minecraft:splash_potion[minecraft:potion_contents={potion:"minecraft:strong_healing"}]
give @s minecraft:splash_potion[minecraft:potion_contents={potion:"minecraft:strong_healing"}]
give @s minecraft:splash_potion[minecraft:potion_contents={potion:"minecraft:strong_healing"}]
give @s minecraft:splash_potion[minecraft:potion_contents={potion:"minecraft:strong_healing"}]
give @s minecraft:golden_carrot 32
scoreboard players set #kit pb 4
execute as @e[type=minecraft:mannequin,tag=pbbot] run function preformbot:gear
tellraw @s {text:"Pot kit ready",color:"aqua"}
