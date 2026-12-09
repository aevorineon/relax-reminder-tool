#!/bin/sh
# 升级助手不在旧应用目录中运行。成功保留备份，失败恢复旧目录并重启。
set -eu
old_pid=$1 target=$2 staged=$3 executable=$4 receipt=$5 token=$6
expected_version=${7:-}
cd "$(dirname "$receipt")"
case "$(basename "$target")" in RelaxReminder2|RelaxReminder2.app) ;; *) exit 2 ;; esac
test "$(dirname "$(dirname "$staged")")" = "$(dirname "$target")" || exit 2
test "$(basename "$staged")" = "$(basename "$target")" || exit 2
test ! -L "$target" || exit 2
case "$executable" in "$target/bin/RelaxReminder2"|"$target/Contents/MacOS/RelaxReminder2") ;; *) exit 2 ;; esac
attempt=0
while kill -0 "$old_pid" 2>/dev/null; do
    attempt=$((attempt+1)); test "$attempt" -lt 120 || exit 3
    sleep .5
done
backup="$target.previous-$token"
failed="$target.failed-$token"
if ! mv "$target" "$backup"; then "$executable" & exit 4; fi
if ! mv "$staged" "$target"; then mv "$backup" "$target"; "$executable" & exit 4; fi
"$executable" --update-token "$token" &
new_pid=$!
attempt=0
while test "$attempt" -lt 60; do
    if test -f "$receipt"; then
        actual=$(cat "$receipt")
        if test -z "$expected_version" || test "$actual" = "ready:$expected_version"; then
            printf 'Installed and started version %s\n' "$expected_version"
            exit 0
        fi
        break
    fi
    sleep .5
    attempt=$((attempt+1))
done
kill "$new_pid" 2>/dev/null || true
mv "$target" "$failed"
mv "$backup" "$target"
"$executable" --update-failed &
exit 5
