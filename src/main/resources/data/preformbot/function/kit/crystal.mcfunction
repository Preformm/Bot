clear @s *[minecraft:custom_data~{pbkit:1b}]
scoreboard players set #kit pb 3
give @s minecraft:diamond_sword[custom_data={pbkit:1b},enchantments={"minecraft:sharpness":2},unbreakable={}] 1
give @s minecraft:diamond_pickaxe[custom_data={pbkit:1b},enchantments={"minecraft:efficiency":3},unbreakable={}] 1
give @s minecraft:end_crystal[custom_data={pbkit:1b}] 64
give @s minecraft:obsidian[custom_data={pbkit:1b}] 64
give @s minecraft:ender_pearl[custom_data={pbkit:1b}] 16
give @s minecraft:golden_apple[custom_data={pbkit:1b}] 32
give @s minecraft:totem_of_undying[custom_data={pbkit:1b}] 1
give @s minecraft:totem_of_undying[custom_data={pbkit:1b}] 1
give @s minecraft:totem_of_undying[custom_data={pbkit:1b}] 1
give @s minecraft:totem_of_undying[custom_data={pbkit:1b}] 1
give @s minecraft:cooked_beef[custom_data={pbkit:1b}] 32
item replace entity @s weapon.offhand with minecraft:totem_of_undying[custom_data={pbkit:1b}]
execute if score #myarmor pb matches 0 run function preformbot:armor/me0
execute if score #myarmor pb matches 1 run function preformbot:armor/me1
execute if score #myarmor pb matches 2 run function preformbot:armor/me2
execute if score #myarmor pb matches 3 run function preformbot:armor/me3
execute if score #myarmor pb matches 4 run function preformbot:armor/me4
execute as @e[type=minecraft:mannequin,tag=pbbot] run function preformbot:gear
