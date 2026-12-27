execute store success score #c pb if entity @s[tag=pbcombo]
execute if score #c pb matches 1 run function preformbot:combo_off
execute if score #c pb matches 0 run function preformbot:combo_on
