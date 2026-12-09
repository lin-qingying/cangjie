#!/usr/bin/env bash
# 恢复 WSL 重启后丢失的验证挂载，复用已有 Ubuntu、SDK 和 Git 对象。
set -euo pipefail
linux_root=/home/a/pr17-ubuntu22
test -f "$linux_root/etc/os-release"
for point in proc dev sys; do
    mkdir -p "$linux_root/$point"
    mountpoint -q "$linux_root/$point" || mount --rbind "/$point" "$linux_root/$point"
done
mkdir -p "$linux_root/toolchains" "$linux_root/root/.gradle" "$linux_root/mnt/d/code/intellij/cangjie"
mountpoint -q "$linux_root/toolchains" || mount --bind /home/a "$linux_root/toolchains"
mountpoint -q "$linux_root/root/.gradle" || mount --bind /home/a/.gradle "$linux_root/root/.gradle"
mountpoint -q "$linux_root/mnt/d/code/intellij/cangjie" || mount --bind /mnt/d/code/intellij/cangjie "$linux_root/mnt/d/code/intellij/cangjie"
test -d "$linux_root/toolchains/pr17-linux/.git"
mkdir -p "$linux_root/validation-authoring"
mountpoint -q "$linux_root/validation-authoring" || mount --bind /mnt/c/Users/lin17/.codex/worktrees/cjmp-pr17-regression/cangjie "$linux_root/validation-authoring"
exec chroot "$linux_root" /bin/bash --noprofile --norc "$@"
