execute as @a[tag=!pb_got4] run function preformbot:give
scoreboard players enable @a pbot
execute as @a[scores={pbot=1..}] at @s run function preformbot:handle
