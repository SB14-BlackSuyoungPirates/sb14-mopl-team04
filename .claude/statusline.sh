#!/usr/bin/env bash
input=$(cat)

hud_dir=$(ls -d "${CLAUDE_CONFIG_DIR:-$HOME/.claude}"/plugins/cache/*/claude-hud/*/ 2>/dev/null | sort -V | tail -1)
node_bin=$(command -v node || ls /opt/homebrew/bin/node /usr/local/bin/node 2>/dev/null | head -1)
if [ -n "$hud_dir" ] && [ -n "$node_bin" ]; then
  cols=${COLUMNS:-}
  case "$cols" in ""|*[!0-9]*) cols=$(stty size 2>/dev/null </dev/tty | awk '{print $2}') ;; esac
  case "$cols" in ""|*[!0-9]*) cols=120 ;; esac
  printf '%s' "$input" | COLUMNS=$(( cols > 4 ? cols - 4 : 1 )) "$node_bin" "${hud_dir}dist/index.js"
fi

target=1801094400 # 2027-01-28 09:00 (KST) 최종 발표
left=$(( target - $(date +%s) ))
if (( left <= 0 )); then
  printf '\033[1;35m🎉 최종 발표 시간이에요!\033[0m\n'
  exit 0
fi
days=$(( left / 86400 ))
color='1;34'
(( days <= 30 )) && color='1;33'
(( days <= 7 )) && color='1;31'
printf "\033[${color}m⏰ 최종 발표까지 %d일 %02d:%02d:%02d\033[0m\n" \
  "$days" $(( left % 86400 / 3600 )) $(( left % 3600 / 60 )) $(( left % 60 ))
