Как заменить музыку деревни и боя на свою (например, оригинальный OST Clash of Clans):

1. Подготовьте аудиофайлы в формате OGG Vorbis (.ogg — НЕ .mp3, НЕ .wav и НЕ Opus!).
   Например, с помощью ffmpeg:
     ffmpeg -i "home_music.mp3" -c:a libvorbis -q:a 5 -ar 44100 village_theme.ogg
     ffmpeg -i "combat_music.mp3" -c:a libvorbis -q:a 5 -ar 44100 battle_theme.ogg

2. Положите файлы прямо в эту папку:
     - village_theme.ogg   (играет в деревне пешком и в режиме F8)
     - battle_theme.ogg    (играет во время разведки и атаки вражеской базы)
   (Если хотите добавить сразу несколько треков деревни, см. ../sounds.json.example.)

3. Скопируйте всю папку music-pack-template (или упакуйте её содержимое в .zip,
   чтобы pack.mcmeta лежал в корне архива) в папку:
     .minecraft/resourcepacks/

4. В Minecraft откройте: Настройки -> Наборы ресурсов -> включите этот набор (выше "Mod Resources").
   Также проверьте: Настройки -> Музыка и звуки -> ползунок "Музыка" должен быть > 0%.
