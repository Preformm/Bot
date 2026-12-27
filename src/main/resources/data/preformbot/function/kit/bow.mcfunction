clear @s *[minecraft:custom_data~{pbkit:1b}]
scoreboard players set #kit pb 6
give @s minecraft:bow[custom_data={pbkit:1b},enchantments={"minecraft:power":2},unbreakable={}] 1
give @s minecraft:crossbow[custom_data={pbkit:1b},enchantments={"minecraft:quick_charge":2},unbreakable={}] 1
give @s minecraft:arrow[custom_data={pbkit:1b}] 64
give @s minecraft:arrow[custom_data={pbkit:1b}] 64
give @s minecraft:diamond_sword[custom_data={pbkit:1b},enchantments={"minecraft:sharpness":2},unbreakable={}] 1
give @s minecraft:golden_apple[custom_data={pbkit:1b}] 8
give @s minecraft:cooked_beef[custom_data={pbkit:1b}] 32
give @s minecraft:oak_planks[custom_data={pbkit:1b}] 64
give @s minecraft:ender_pearl[custom_data={pbkit:1b}] 4
item replace entity @s weapon.offhand with minecraft:shield[custom_data={pbkit:1b}]
execute if score #myarmor pb matches 0 run function preformbot:armor/me0
execute if score #myarmor pb matches 1 run function preformbot:armor/me1
execute if score #myarmor pb matches 2 run function preformbot:armor/me2
execute if score #myarmor pb matches 3 run function preformbot:armor/me3
execute if score #myarmor pb matches 4 run function preformbot:armor/me4
execute as @e[type=minecraft:mannequin,tag=pbbot] run function preformbot:gear
