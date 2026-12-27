execute as @a[tag=!pb_got3] run function preformbot:give
scoreboard players enable @a pbot
execute as @a[scores={pb_use=1..}] if items entity @s weapon.mainhand minecraft:carrot_on_a_stick[minecraft:custom_data~{pbremote:1b}] run dialog show @s preformbot:main
scoreboard players reset @a pb_use
execute as @a[scores={pbot=1..}] at @s run function preformbot:handle
