#!/bin/sh
# POSIX 升级助手的真实文件替换与失败回滚测试；只运行临时目录里的 shell 假应用。
set -eu
repo=$(CDPATH= cd -- "$(dirname "$0")/.." && pwd)
mkdir -p "$repo/target"
work=$(mktemp -d "$repo/target/update-unix.XXXXXX")
last_pid_file=""
cleanup() {
    if test -n "$last_pid_file" && test -f "$last_pid_file"; then
        kill "$(cat "$last_pid_file")" 2>/dev/null || true
    fi
}
trap cleanup EXIT INT TERM
for scenario in success rollback wrong-version legacy; do
    parent="$work/$scenario"
    if test "$(uname -s)" = Darwin; then app_name=RelaxReminder2.app; launcher=Contents/MacOS/RelaxReminder2; else app_name=RelaxReminder2; launcher=bin/RelaxReminder2; fi
    target="$parent/$app_name"
    staged="$parent/.RelaxReminder2-update-fixture/$app_name"
    mkdir -p "$(dirname "$target/$launcher")" "$(dirname "$staged/$launcher")" "$parent/receipts"
    export RELAX_TEST_RECEIPTS="$parent/receipts"
    export RELAX_TEST_PID="$parent/child-pid"
    export RELAX_TEST_APP_ROOT="$target"
    if test "$scenario" = wrong-version; then export RELAX_TEST_VERSION=2.1.0; else export RELAX_TEST_VERSION=2.1.2; fi
    last_pid_file=$RELAX_TEST_PID
    cat > "$target/$launcher" <<'APP'
#!/bin/sh
app_root=$RELAX_TEST_APP_ROOT
test ! -f "$app_root/fail" || exit 1
echo $$ > "$RELAX_TEST_PID"
if test "${1:-}" = --update-token; then printf 'ready:%s' "$RELAX_TEST_VERSION" > "$RELAX_TEST_RECEIPTS/ready-$2"; fi
exec sleep 60
APP
    cp "$target/$launcher" "$staged/$launcher"
    chmod +x "$target/$launcher" "$staged/$launcher"
    printf old > "$target/marker"
    printf new > "$staged/marker"
    if test "$scenario" = rollback; then touch "$staged/fail"; fi
    "$target/$launcher" &
    old_pid=$!
    token="fixture-$scenario"
    if test "$scenario" = legacy; then expected_version=""; else expected_version=2.1.2; fi
    /bin/sh "$repo/src/main/resources/updater/install.sh" "$old_pid" "$target" "$staged" "$target/$launcher" "$parent/receipts/ready-$token" "$token" "$expected_version" > "$parent/install.log" 2>&1 &
    helper=$!
    sleep 1
    kill "$old_pid"
    wait "$old_pid" 2>/dev/null || true
    wait "$helper" || true
    if test "$scenario" = success || test "$scenario" = legacy; then
        test "$(cat "$target/marker")" = new
        test -f "$parent/receipts/ready-$token"
    else
        test "$(cat "$target/marker")" = old
    fi
    sleep .5
    cleanup
    printf '%s passed\n' "$scenario"
done
