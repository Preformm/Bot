scoreboard objectives add pbot trigger
scoreboard objectives add pb_use minecraft.used:minecraft.carrot_on_a_stick
scoreboard objectives add pb dummy
execute if score #diff pb matches 4.. run scoreboard players set #diff pb 3
execute unless score #diff pb matches 1..3 run scoreboard players set #diff pb 2
execute unless score #armor pb matches 0..4 run scoreboard players set #armor pb 3
execute unless score #kit pb matches 1..6 run scoreboard players set #kit pb 1
scoreboard players set #pvp pb 1
