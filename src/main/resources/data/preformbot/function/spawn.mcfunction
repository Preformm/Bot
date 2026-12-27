scoreboard players set #pvp pb 1
function preformbot:remove
execute rotated ~ 0 run summon minecraft:mannequin ^ ^ ^5 {Tags:["pbbot","pbnew"],CustomName:{text:"❤ 10",color:"red"},CustomNameVisible:1b,hide_description:1b,profile:{texture:"preformbot:entity/bot_skin",model:"wide"}}
execute as @e[type=minecraft:mannequin,tag=pbnew] run function preformbot:stats
execute as @e[type=minecraft:mannequin,tag=pbnew] run function preformbot:gear
tag @e[tag=pbnew] remove pbnew
tellraw @s {text:"Bot spawned. Press PvP in the Remote to start.",color:"aqua"}
