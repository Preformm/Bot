scoreboard players add #pvp pb 1
execute if score #pvp pb matches 3.. run scoreboard players set #pvp pb 1
execute if score #pvp pb matches 2 run tellraw @s {text:"PvP STARTED",color:"green",bold:true}
execute if score #pvp pb matches 1 run tellraw @s {text:"PvP STOPPED",color:"red",bold:true}
