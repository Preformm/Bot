scoreboard players operation #v pb = @s pbot
scoreboard players reset @s pbot
execute if score #v pb matches 10 run function preformbot:spawn
execute if score #v pb matches 11 run function preformbot:remove
execute if score #v pb matches 12 run function preformbot:heal
execute if score #v pb matches 13 run function preformbot:pvp
execute if score #v pb matches 14 run function preformbot:combo
execute if score #v pb matches 21 run scoreboard players set #diff pb 1
execute if score #v pb matches 21 run execute as @e[type=minecraft:mannequin,tag=pbbot] run function preformbot:stats
execute if score #v pb matches 21 run execute as @e[type=minecraft:mannequin,tag=pbbot] run function preformbot:gear
execute if score #v pb matches 22 run scoreboard players set #diff pb 2
execute if score #v pb matches 22 run execute as @e[type=minecraft:mannequin,tag=pbbot] run function preformbot:stats
execute if score #v pb matches 22 run execute as @e[type=minecraft:mannequin,tag=pbbot] run function preformbot:gear
execute if score #v pb matches 23 run scoreboard players set #diff pb 3
execute if score #v pb matches 23 run execute as @e[type=minecraft:mannequin,tag=pbbot] run function preformbot:stats
execute if score #v pb matches 23 run execute as @e[type=minecraft:mannequin,tag=pbbot] run function preformbot:gear
execute if score #v pb matches 24 run scoreboard players set #diff pb 4
execute if score #v pb matches 24 run execute as @e[type=minecraft:mannequin,tag=pbbot] run function preformbot:stats
execute if score #v pb matches 24 run execute as @e[type=minecraft:mannequin,tag=pbbot] run function preformbot:gear
execute if score #v pb matches 31 run function preformbot:kit/sword
execute if score #v pb matches 32 run function preformbot:kit/mace
execute if score #v pb matches 33 run function preformbot:kit/crystal
execute if score #v pb matches 34 run function preformbot:kit/pot
execute if score #v pb matches 35 run function preformbot:kit/sumo
execute if score #v pb matches 36 run function preformbot:kit/bow
execute if score #v pb matches 40 run scoreboard players set #myarmor pb 0
execute if score #v pb matches 40 run function preformbot:armor/me0
execute if score #v pb matches 50 run scoreboard players set #armor pb 0
execute if score #v pb matches 50 run execute as @e[type=minecraft:mannequin,tag=pbbot] run function preformbot:gear
execute if score #v pb matches 41 run scoreboard players set #myarmor pb 1
execute if score #v pb matches 41 run function preformbot:armor/me1
execute if score #v pb matches 51 run scoreboard players set #armor pb 1
execute if score #v pb matches 51 run execute as @e[type=minecraft:mannequin,tag=pbbot] run function preformbot:gear
execute if score #v pb matches 42 run scoreboard players set #myarmor pb 2
execute if score #v pb matches 42 run function preformbot:armor/me2
execute if score #v pb matches 52 run scoreboard players set #armor pb 2
execute if score #v pb matches 52 run execute as @e[type=minecraft:mannequin,tag=pbbot] run function preformbot:gear
execute if score #v pb matches 43 run scoreboard players set #myarmor pb 3
execute if score #v pb matches 43 run function preformbot:armor/me3
execute if score #v pb matches 53 run scoreboard players set #armor pb 3
execute if score #v pb matches 53 run execute as @e[type=minecraft:mannequin,tag=pbbot] run function preformbot:gear
execute if score #v pb matches 44 run scoreboard players set #myarmor pb 4
execute if score #v pb matches 44 run function preformbot:armor/me4
execute if score #v pb matches 54 run scoreboard players set #armor pb 4
execute if score #v pb matches 54 run execute as @e[type=minecraft:mannequin,tag=pbbot] run function preformbot:gear
execute if score #v pb matches 15 run function preformbot:clear_items
