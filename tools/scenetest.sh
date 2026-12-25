#!/bin/sh
# Runs port/DevScene (LOADER=neoforge|fabric, max 15 min): a new world, every entity, the creative tab, the Lurker book.
# Prints the checks and the errors; screenshots in <loader>/run/screenshots/scene_*.png. Log: build-scene-<loader>.log
cd "$(dirname "$0")/.."
LOADER=${LOADER:-neoforge}
case $LOADER in
	# this checkout's own game only: other checkouts run at the same time
	neoforge) PROC="fml\.modFolders=midnightlurker%%$(printf '%s' "$PWD" | sed 's/[.+]/\\&/g')/" ;;
	fabric) PROC="fabric\.dli\.config=.*$(basename "$PWD" | sed 's/ /@@0020/g; s/[.+]/\\&/g')/" ;;
	*) echo "LOADER must be neoforge or fabric"; exit 2 ;;
esac
LOG=build-scene-$LOADER.log
rm -rf $LOADER/run/saves/ml_scene $LOG
find $LOADER/run/screenshots -name 'scene_*.png' -delete 2>/dev/null
. tools/watchdog.sh
kill_dev() { pkill -f "$PROC" 2>/dev/null; }
run_watched $LOG 900 ./gradlew :$LOADER:runScene --console=plain "$@" < /dev/null
code=$?
kill_dev
grep -E '\[scene\] (CHECK|DONE|spawned|player)' $LOG | sed -E 's/^.*\[scene\] //'
echo "--- errors"
grep -E '/(ERROR|FATAL)\]|\[.*(ERROR|FATAL).*\]|Caused by|Exception' $LOG | sed -E 's/^\[[^]]*\] //' | cut -c1-250 | sort | uniq -c | sort -rn | head -25
exit $code
