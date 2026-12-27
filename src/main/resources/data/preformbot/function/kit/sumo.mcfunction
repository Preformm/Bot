clear @s *[minecraft:custom_data~{pbkit:1b}]
scoreboard players set #kit pb 5
give @s minecraft:cooked_beef[custom_data={pbkit:1b}] 32
execute as @e[type=minecraft:mannequin,tag=pbbot] run function preformbot:gear
