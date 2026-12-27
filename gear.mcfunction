execute if score #kit pb matches 1 run item replace entity @s weapon.mainhand with minecraft:diamond_sword
execute if score #kit pb matches 2 run item replace entity @s weapon.mainhand with minecraft:mace
execute if score #kit pb matches 3 run item replace entity @s weapon.mainhand with minecraft:diamond_sword
execute if score #kit pb matches 4 run item replace entity @s weapon.mainhand with minecraft:diamond_sword
execute if score #kit pb matches 5 run item replace entity @s weapon.mainhand with minecraft:air
execute if score #kit pb matches 6 run item replace entity @s weapon.mainhand with minecraft:bow
item replace entity @s weapon.offhand with minecraft:air
execute if score #kit pb matches 3 run item replace entity @s weapon.offhand with minecraft:totem_of_undying
execute if score #armor pb matches 0 run function preformbot:armor/bot0
execute if score #armor pb matches 1 run function preformbot:armor/bot1
execute if score #armor pb matches 2 run function preformbot:armor/bot2
execute if score #armor pb matches 3 run function preformbot:armor/bot3
execute if score #armor pb matches 4 run function preformbot:armor/bot4
execute if score #kit pb matches 5 run function preformbot:armor/bot0
execute if score #diff pb matches 4 run item replace entity @s weapon.mainhand with minecraft:air
execute if score #diff pb matches 4 run item replace entity @s weapon.offhand with minecraft:air
execute if score #diff pb matches 4 run function preformbot:armor/bot0
effect clear @s minecraft:resistance
execute if score #diff pb matches 4 run effect give @s minecraft:resistance infinite 4 true
