#!/bin/sh
# macOS/Linux 独立升级助手。由 UpdateService 传入已校验目录，不通过网络下载文件。
# 参数依次为旧进程、正式目录、临时目录、启动器、回执文件、令牌、可选目标版本。
# 等旧进程退出后先备份再替换；新程序写入匹配版本的回执才算成功，否则恢复旧目录。
# 在缓存目录运行，避免当前工作目录占住正在被替换的应用。成功后由新应用清理旧备份，不操作数据库。
set -eu
old_pid=$1 target=$2 staged=$3 executable=$4 receipt=$5 token=$6
expected_version=${7:-}
# 令牌只能是 UUID，不能作为任意路径的一部分。
printf '%s' "$token" | grep -Eq '^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$' || exit 2
cd "$(dirname "$receipt")"
case "$(basename "$target")" in ${tool.launcher}|${tool.launcher}.app) ;; *) exit 2 ;; esac
test "$(dirname "$(dirname "$staged")")" = "$(dirname "$target")" || exit 2
test "$(basename "$staged")" = "$(basename "$target")" || exit 2
test ! -L "$target" || exit 2
case "$executable" in "$target/bin/${tool.launcher}"|"$target/Contents/MacOS/${tool.launcher}") ;; *) exit 2 ;; esac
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
            printf 'installed:%s\n' "$expected_version" > "$(dirname "$receipt")/installed-$token" || true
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
