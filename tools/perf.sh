#!/bin/sh
# port/PerfScene (LOADER=neoforge|fabric, max 20 min): server tick and the natural spawn checks. Log: build-perf-<loader>.log
cd "$(dirname "$0")/.."
LOADER=${LOADER:-neoforge}
case $LOADER in
	# this checkout's own game only: other checkouts run at the same time
	neoforge) PROC="fml\.modFolders=midnightlurker%%$(printf '%s' "$PWD" | sed 's/[.+]/\\&/g')/" ;;
	fabric) PROC="fabric\.dli\.config=.*$(basename "$PWD" | sed 's/ /@@0020/g; s/[.+]/\\&/g')/" ;;
	*) echo "LOADER must be neoforge or fabric"; exit 2 ;;
esac
LOG=build-perf-$LOADER.log
rm -rf $LOADER/run/saves/ml_perf $LOG $LOADER/run/perf.jfr
. tools/watchdog.sh
kill_dev() { pkill -f "$PROC" 2>/dev/null; }
# the measuring windows log nothing for up to 105 s
STALL=240
run_watched $LOG 1200 ./gradlew :$LOADER:runPerf --console=plain "$@" < /dev/null
code=$?
kill_dev
grep -E '\[perf\] (PERF|DONE|[0-9]+ Lurker)' $LOG | sed -E 's/^.*\[perf\] //'
echo "--- errors"
grep -E '/(ERROR|FATAL)\]|\[.*(ERROR|FATAL).*\]|Caused by|Exception' $LOG | sed -E 's/^\[[^]]*\] //' | cut -c1-250 | sort | uniq -c | sort -rn | head -15
exit $code
