scoreboard players add #combo pb 1
execute if score #combo pb matches 3.. run scoreboard players set #combo pb 1
execute if score #combo pb matches 2 run attribute @s minecraft:attack_speed base set 40
execute if score #combo pb matches 1 run attribute @s minecraft:attack_speed base set 4
