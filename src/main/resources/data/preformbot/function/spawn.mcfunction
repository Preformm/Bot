function preformbot:remove
execute rotated ~ 0 run summon minecraft:mannequin ^ ^ ^5 {Tags:["pbbot","pbnew"],CustomName:"Preform Bot",CustomNameVisible:1b,hide_description:1b,profile:{texture:"preformbot:entity/bot_skin",model:"wide"}}
execute as @e[type=minecraft:mannequin,tag=pbnew] run function preformbot:stats
execute as @e[type=minecraft:mannequin,tag=pbnew] run function preformbot:gear
tag @e[tag=pbnew] remove pbnew
tellraw @s {text:"Preform Bot is here. Fight!",color:"aqua"}
