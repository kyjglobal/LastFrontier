#!/usr/bin/env sh
# Launch the hybrid Forge/Bukkit server through Arclight so mods and plugins both load.
java @user_jvm_args.txt -jar arclight.jar nogui "$@"
