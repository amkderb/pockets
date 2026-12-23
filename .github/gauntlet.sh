#!/usr/bin/env bash
set -uo pipefail

OUT=gauntlet
APK=gauntlet-apk/pockets.apk
PKG=com.ace.pockets

adb() { timeout "${ADB_TIMEOUT:-45}" adb "$@"; }

mkdir -p "$OUT"
ADB_TIMEOUT=90 adb wait-for-device
adb shell input keyevent 82 || true
adb shell settings put global hide_error_dialogs 1 || true
adb shell wm size 1080x2340 > "$OUT/wmsize.txt" 2>&1 || true
sleep 2
ADB_TIMEOUT=300 adb install -r "$APK" > "$OUT/install.txt" 2>&1 || { cat "$OUT/install.txt"; exit 1; }
adb shell pm clear "$PKG" > "$OUT/clear.txt" 2>&1 || true
adb logcat -c || true
sleep 3

SIZE=$(adb shell wm size | tr -d '\r' | grep -o '[0-9]*x[0-9]*' | tail -1)
W=${SIZE%x*}
H=${SIZE#*x}
echo "screen ${W}x${H}" > "$OUT/screen.txt"
: > "$OUT/checks.txt"
: > "$OUT/taps.txt"

check() {
  local name="$1" needle="$2" file="$3"
  if grep -qF -- "$needle" "$file" 2>/dev/null; then
    echo "$name: YES" >> "$OUT/checks.txt"
  else
    echo "$name: NO" >> "$OUT/checks.txt"
  fi
}

check_any() {
  local name="$1" needle="$2"; shift 2
  if grep -qF -- "$needle" "$@" 2>/dev/null; then
    echo "$name: YES" >> "$OUT/checks.txt"
  else
    echo "$name: NO" >> "$OUT/checks.txt"
  fi
}

launch() {
  adb shell am force-stop "$PKG" || true
  sleep 1
  adb shell am start -W -n "$PKG/.MainActivity" "$@" > "$OUT/last_start.txt" 2>&1 || true
}

shot() {
  sleep "$2"
  adb exec-out screencap -p > "$OUT/$1.png" 2>/dev/null || true
  if [ ! -s "$OUT/$1.png" ]; then
    sleep 2
    adb exec-out screencap -p > "$OUT/$1.png" 2>/dev/null || true
  fi
  echo "shot $1"
}

dump_ui() {
  rm -f "$OUT/$1.xml"
  adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true
  for _i in 1 2 3; do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb pull /sdcard/ui.xml "$OUT/$1.xml" >/dev/null 2>&1 || true
    if [ -s "$OUT/$1.xml" ]; then return 0; fi
    sleep 2
  done
}

kb_shown() {
  if adb shell dumpsys input_method 2>/dev/null | tr -d '\r' | grep -q 'mInputShown=true'; then echo yes; else echo no; fi
}

kb_off() {
  if [ "$(kb_shown)" = "yes" ]; then
    adb shell input keyevent 4 || true
    sleep 1
    echo "keyboard closed with BACK" >> "$OUT/taps.txt"
  fi
}

scroll_down() {
  adb shell input swipe $((W / 2)) $((H * 78 / 100)) $((W / 2)) $((H * 38 / 100)) 320 || true
  sleep 2
}

scroll_top() {
  for _i in 1 2 3; do
    adb shell input swipe $((W / 2)) $((H * 35 / 100)) $((W / 2)) $((H * 86 / 100)) 250 || true
  done
  sleep 2
}

tap_text() {
  local want="$1"
  local mode="${2:-exact}"
  dump_ui last
  local coords
  coords=$(python3 - "$OUT/last.xml" "$want" "$mode" "$H" "$W" <<'PY'
import sys, re, xml.etree.ElementTree as ET
path, want, mode, H, W = sys.argv[1], sys.argv[2], sys.argv[3], int(sys.argv[4]), int(sys.argv[5])
try:
    root = ET.parse(path).getroot()
except Exception:
    print(''); sys.exit(0)
parent = {c: p for p in root.iter() for c in p}

def own_bounds(n):
    m = re.match(r'\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]', n.get('bounds') or '')
    if not m:
        return None
    x1, y1, x2, y2 = (int(m.group(i)) for i in (1, 2, 3, 4))
    if x2 > x1 and y2 > y1:
        return (x1, y1, x2, y2)
    return None

def bounds(n):
    cur = n
    for _ in range(6):
        if cur is None:
            return None
        b = own_bounds(cur)
        if b is not None:
            return b
        cur = parent.get(cur)
    return None

best_exact = None
best_any = None
for n in root.iter('node'):
    txt = (n.get('text') or '').strip()
    desc = (n.get('content-desc') or '').strip()
    b = bounds(n)
    if b is None:
        continue
    x1, y1, x2, y2 = b
    cx, cy = (x1 + x2) // 2, (y1 + y2) // 2
    if not (10 <= cx < W - 10 and 10 <= cy < H - 10):
        continue
    area = (x2 - x1) * (y2 - y1)
    for cand in (txt, desc):
        if not cand:
            continue
        if cand == want:
            if best_exact is None or area > best_exact[0]:
                best_exact = (area, cx, cy)
        if mode != 'exact' and want.lower() in cand.lower():
            if best_any is None or area > best_any[0]:
                best_any = (area, cx, cy)
best = best_exact if best_exact is not None else (best_any if mode != 'exact' else None)
if best is not None:
    print(f"{best[1]} {best[2]}")
PY
)
  coords=$(echo "$coords" | tr -d '\r' | tail -1)
  if [ -n "$coords" ]; then
    adb shell input tap $coords
    sleep 1
    echo "tapped [$want] at $coords" | tee -a "$OUT/taps.txt"
    return 0
  else
    echo "NOT FOUND: [$want]" | tee -a "$OUT/taps.txt"
    return 1
  fi
}

tap_scroll() {
  local want="$1" tries="${2:-4}"
  for _j in $(seq 1 "$tries"); do
    if tap_text "$want" exact; then return 0; fi
    scroll_down
  done
  return 1
}

scroll_up() {
  adb shell input swipe $((W / 2)) $((H * 40 / 100)) $((W / 2)) $((H * 82 / 100)) 300 || true
  sleep 2
}

tap_up_scroll() {
  local want="$1" tries="${2:-4}"
  for _j in $(seq 1 "$tries"); do
    if tap_text "$want" exact; then return 0; fi
    scroll_up
  done
  return 1
}

clear_field() {
  local want="$1" count="${2:-12}"
  if ! tap_text "$want" exact; then return 1; fi
  sleep 1
  adb shell input keyevent 123 || true
  for _k in $(seq 1 "$count"); do adb shell input keyevent 67 || true; done
  sleep 1
}

absent() {
  local name="$1" needle="$2" file="$3"
  if grep -qF -- "$needle" "$file" 2>/dev/null; then
    echo "$name: NO" >> "$OUT/checks.txt"
  else
    echo "$name: YES" >> "$OUT/checks.txt"
  fi
}

order_check() {
  local name="$1" first="$2" second="$3" file="$4"
  local a b
  a=$(grep -ob -- "text=\"$first\"" "$file" 2>/dev/null | head -1 | cut -d: -f1)
  b=$(grep -ob -- "text=\"$second\"" "$file" 2>/dev/null | head -1 | cut -d: -f1)
  if [ -n "$a" ] && [ -n "$b" ] && [ "$a" -lt "$b" ]; then
    echo "$name: YES" >> "$OUT/checks.txt"
  else
    echo "$name: NO" >> "$OUT/checks.txt"
  fi
}


order_check_sub() {
  local name="$1" first="$2" second="$3" file="$4"
  local a b
  a=$(grep -ob -- "$first" "$file" 2>/dev/null | head -1 | cut -d: -f1)
  b=$(grep -ob -- "$second" "$file" 2>/dev/null | head -1 | cut -d: -f1)
  if [ -n "$a" ] && [ -n "$b" ] && [ "$a" -lt "$b" ]; then
    echo "$name: YES" >> "$OUT/checks.txt"
  else
    echo "$name: NO" >> "$OUT/checks.txt"
  fi
}

# ---------- 1. onboarding ----------
launch
shot 01-onboarding 2
dump_ui 01-onboarding
check "onboarding title" "POCKETS" "$OUT/01-onboarding.xml"
check "onboarding tagline" "MONEY, SORTED." "$OUT/01-onboarding.xml"
check "onboarding name field" "Your name" "$OUT/01-onboarding.xml"
check "onboarding currency label" "CURRENCY" "$OUT/01-onboarding.xml"
check "onboarding currency field" "EGP" "$OUT/01-onboarding.xml"
check "onboarding allowance label" "MONTHLY ALLOWANCE (OPTIONAL)" "$OUT/01-onboarding.xml"
check "onboarding start button" "START" "$OUT/01-onboarding.xml"
tap_text "Your name" exact || true
sleep 1
adb shell input text "Ace" || true
sleep 1
kb_off
sleep 1
tap_text "START" exact || true
sleep 2

# ---------- 2. home empty state ----------
shot 02-home-empty 1
dump_ui 02-home-empty
check "home greeting" "Hi, Ace" "$OUT/02-home-empty.xml"
check "home balance label" "BALANCE" "$OUT/02-home-empty.xml"
check "home balance zero" "EGP 0" "$OUT/02-home-empty.xml"
check "home spent label" "SPENT THIS MONTH" "$OUT/02-home-empty.xml"
check "home income label" "INCOME THIS MONTH" "$OUT/02-home-empty.xml"
check "home add expense button" "+ EXPENSE" "$OUT/02-home-empty.xml"
check "home add income button" "+ INCOME" "$OUT/02-home-empty.xml"
check "home empty state" "No transactions yet" "$OUT/02-home-empty.xml"
scroll_down
sleep 1
dump_ui 02-home-empty-b
scroll_down
sleep 1
dump_ui 02-home-empty-c
scroll_top
check_any "home donut title" "SPENDING BY CATEGORY" "$OUT/02-home-empty.xml" "$OUT/02-home-empty-b.xml" "$OUT/02-home-empty-c.xml"
check_any "home donut empty" "No spending this month yet." "$OUT/02-home-empty.xml" "$OUT/02-home-empty-b.xml" "$OUT/02-home-empty-c.xml"
check_any "home bars title" "LAST 6 MONTHS" "$OUT/02-home-empty.xml" "$OUT/02-home-empty-b.xml" "$OUT/02-home-empty-c.xml"
check "home today line" "TODAY" "$OUT/02-home-empty.xml"
check "home avg per day line" "AVG / DAY" "$OUT/02-home-empty.xml"
check_any "home last month line" "Last month: EGP 0" "$OUT/02-home-empty.xml" "$OUT/02-home-empty-b.xml" "$OUT/02-home-empty-c.xml"

# ---------- 3. add expenses and income ----------
tap_text "+ EXPENSE" exact || true
sleep 1
dump_ui 03-add-expense
check "expense dialog title" "NEW EXPENSE" "$OUT/03-add-expense.xml"
check "expense amount field" "Amount" "$OUT/03-add-expense.xml"
check "expense category food" "Food" "$OUT/03-add-expense.xml"
check "expense note field" "Note" "$OUT/03-add-expense.xml"
check "expense save button" "SAVE" "$OUT/03-add-expense.xml"
check "expense date today chip" "TODAY" "$OUT/03-add-expense.xml"
check "expense date yesterday chip" "YESTERDAY" "$OUT/03-add-expense.xml"
tap_text "Amount" exact || true
sleep 1
adb shell input text "150" || true
sleep 1
kb_off
sleep 1
tap_text "Food" any || true
sleep 1
tap_text "Note" exact || true
sleep 1
adb shell input text "Lunch" || true
sleep 1
kb_off
sleep 1
shot 03b-add-expense-filled 1
tap_text "SAVE" exact || true
sleep 2
dump_ui 04-home-after-expense
check "home balance after expense" "-EGP 150" "$OUT/04-home-after-expense.xml"
check "home spent after expense" "EGP 150" "$OUT/04-home-after-expense.xml"

# second expense: 60 Transport Bus
tap_text "+ EXPENSE" exact || true
sleep 1
tap_text "Amount" exact || true
sleep 1
adb shell input text "60" || true
sleep 1
kb_off
sleep 1
tap_text "Transport" any || true
sleep 1
tap_text "Note" exact || true
sleep 1
adb shell input text "Bus" || true
sleep 1
kb_off
sleep 1
tap_text "SAVE" exact || true
sleep 2

# third expense: 40 Games Skins
tap_text "+ EXPENSE" exact || true
sleep 1
tap_text "Amount" exact || true
sleep 1
adb shell input text "40" || true
sleep 1
kb_off
sleep 1
tap_text "Games" any || true
sleep 1
tap_text "Note" exact || true
sleep 1
adb shell input text "Skins" || true
sleep 1
kb_off
sleep 1
tap_text "SAVE" exact || true
sleep 2

# income: 500 Gift
tap_text "+ INCOME" exact || true
sleep 1
dump_ui 05-add-income
check "income dialog title" "NEW INCOME" "$OUT/05-add-income.xml"
check "income category income" "Income" "$OUT/05-add-income.xml"
tap_text "Amount" exact || true
sleep 1
adb shell input text "500" || true
sleep 1
kb_off
sleep 1
tap_text "Note" exact || true
sleep 1
adb shell input text "Gift" || true
sleep 1
kb_off
sleep 1
tap_text "SAVE" exact || true
sleep 2
shot 05b-home-after-income 1
dump_ui 05b-home-after-income
check "home balance 250" "EGP 250" "$OUT/05b-home-after-income.xml"
check "home income 500" "EGP 500" "$OUT/05b-home-after-income.xml"
check "home spent 250" "EGP 250" "$OUT/05b-home-after-income.xml"

# charts with data
scroll_down
sleep 1
dump_ui 05c-home-charts
scroll_down
sleep 1
dump_ui 05d-home-charts
scroll_top
check_any "home donut legend food" "Food" "$OUT/05c-home-charts.xml" "$OUT/05d-home-charts.xml"
check_any "home donut legend games" "Games" "$OUT/05c-home-charts.xml" "$OUT/05d-home-charts.xml"
check_any "home bars total" "Total this month: EGP 250" "$OUT/05c-home-charts.xml" "$OUT/05d-home-charts.xml"

# ---------- 4. money / transactions ----------
tap_text "MONEY" exact || true
sleep 2
shot 06-money 1
dump_ui 06-money
check "money title" "TRANSACTIONS" "$OUT/06-money.xml"
check "money search field" "Search notes or categories" "$OUT/06-money.xml"
check "money all months chip" "ALL MONTHS" "$OUT/06-money.xml"
check "money all cats chip" "ALL CATS" "$OUT/06-money.xml"
check "money all types chip" "ALL TYPES" "$OUT/06-money.xml"
check "money spent chip" "SPENT" "$OUT/06-money.xml"
check "money income chip" "INCOME" "$OUT/06-money.xml"
check "money shows lunch" "Lunch" "$OUT/06-money.xml"
check "money shows gift" "Gift" "$OUT/06-money.xml"
check "money gift amount" "+EGP 500" "$OUT/06-money.xml"
check "money expense amount" "-EGP 150" "$OUT/06-money.xml"
check "money summary count" "4 shown" "$OUT/06-money.xml"
check "money sort chip" "SORT NEWEST" "$OUT/06-money.xml"
tap_text "SORT NEWEST" exact || true
sleep 1
dump_ui 06i-sort-oldest
check "money sort oldest" "SORT OLDEST" "$OUT/06i-sort-oldest.xml"
tap_text "SORT OLDEST" exact || true
sleep 1
dump_ui 06j-sort-biggest
check "money sort biggest" "SORT BIGGEST" "$OUT/06j-sort-biggest.xml"
order_check "money biggest puts gift first" "Gift" "Lunch" "$OUT/06j-sort-biggest.xml"
tap_text "SORT BIGGEST" exact || true
sleep 1
dump_ui 06k-sort-back
check "money sort back to newest" "SORT NEWEST" "$OUT/06k-sort-back.xml"

# search
tap_text "Search notes or categories" exact || true
sleep 1
adb shell input text "Lunch" || true
sleep 1
kb_off
sleep 1
dump_ui 06b-search
check "money search finds lunch" "Lunch" "$OUT/06b-search.xml"
check "money search summary" "1 shown" "$OUT/06b-search.xml"
absent "money search hides gift" 'text="Gift"' "$OUT/06b-search.xml"
clear_field "Lunch" 8
sleep 1
dump_ui 06c-search-cleared
check "money search cleared" "Gift" "$OUT/06c-search-cleared.xml"

# amount search
tap_text "Search notes or categories" exact || true
sleep 1
adb shell input text "150" || true
sleep 1
kb_off
sleep 1
dump_ui 06f-search-amount
check "money amount search finds lunch" "Lunch" "$OUT/06f-search-amount.xml"
check "money amount search summary" "1 shown" "$OUT/06f-search-amount.xml"
absent "money amount search hides gift" 'text="Gift"' "$OUT/06f-search-amount.xml"
clear_field "150" 4
sleep 1
kb_off
sleep 1

# category filter
tap_text "Food" any || true
sleep 1
dump_ui 06d-cat-filter
check "money cat filter shows lunch" "Lunch" "$OUT/06d-cat-filter.xml"
absent "money cat filter hides gift" 'text="Gift"' "$OUT/06d-cat-filter.xml"
tap_text "ALL CATS" exact || true
sleep 1

# type filter
tap_text "INCOME" exact || true
sleep 1
dump_ui 06g-type-income
check "money type filter shows gift" "Gift" "$OUT/06g-type-income.xml"
check "money type filter summary" "1 shown" "$OUT/06g-type-income.xml"
absent "money type filter hides lunch" 'text="Lunch"' "$OUT/06g-type-income.xml"
tap_text "ALL TYPES" exact || true
sleep 1
dump_ui 06h-type-all
check "money type filter reset" "4 shown" "$OUT/06h-type-all.xml"

# month filter chip exists for current month
dump_ui 06e-month-chips
YEAR=$(date +%Y)
check "money month filter chip" "$YEAR" "$OUT/06e-month-chips.xml"

# edit Bus 60 -> 70
tap_scroll "Bus" 3 || true
sleep 1
dump_ui 07-edit-txn
check "edit dialog title" "EDIT TRANSACTION" "$OUT/07-edit-txn.xml"
check "edit dialog delete button" "DELETE" "$OUT/07-edit-txn.xml"
check "edit dialog cancel button" "CANCEL" "$OUT/07-edit-txn.xml"
clear_field "60" 6
adb shell input text "70" || true
sleep 1
kb_off
sleep 1
tap_text "SAVE" exact || true
sleep 2
dump_ui 07b-after-edit
check "edited amount shows" "-EGP 70" "$OUT/07b-after-edit.xml"

# delete Bus
tap_scroll "Bus" 3 || true
sleep 1
tap_text "DELETE" exact || true
sleep 1
dump_ui 07c-delete-confirm
check "delete confirm text" "DELETE THIS TRANSACTION?" "$OUT/07c-delete-confirm.xml"
tap_text "CONFIRM DELETE" exact || true
sleep 2
dump_ui 07d-after-delete
absent "deleted txn gone" 'text="Bus"' "$OUT/07d-after-delete.xml"

# ---------- 5. categories and budgets ----------
tap_text "MORE" exact || true
sleep 2
shot 08-more 1
dump_ui 08-more
check "more split row" "SPLIT BILL" "$OUT/08-more.xml"
check "more categories row" "CATEGORIES &amp; BUDGETS" "$OUT/08-more.xml"
check "more allowance row" "AUTOMATIC ALLOWANCE" "$OUT/08-more.xml"
scroll_down
sleep 1
dump_ui 08b-more
scroll_down
sleep 1
dump_ui 08c-more
scroll_top
check_any "more backup row" "BACKUP" "$OUT/08-more.xml" "$OUT/08b-more.xml" "$OUT/08c-more.xml"
check_any "more recurring row" "RECURRING BILLS" "$OUT/08-more.xml" "$OUT/08b-more.xml" "$OUT/08c-more.xml"
check_any "more ask pally button" "ASK PALLY" "$OUT/08-more.xml" "$OUT/08b-more.xml" "$OUT/08c-more.xml"
check_any "more settings row" "SETTINGS" "$OUT/08-more.xml" "$OUT/08b-more.xml" "$OUT/08c-more.xml"

tap_scroll "CATEGORIES & BUDGETS" 4 || true
sleep 2
shot 09-cats 1
dump_ui 09-cats
check "cats title" "CATEGORIES &amp; BUDGETS" "$OUT/09-cats.xml"
check "cats new button" "+ NEW CATEGORY" "$OUT/09-cats.xml"
check "cats food" "Food" "$OUT/09-cats.xml"
check "cats income tag" "INCOME" "$OUT/09-cats.xml"
check "cats no budget" "No budget" "$OUT/09-cats.xml"

tap_text "Food" any || true
sleep 1
dump_ui 10-cat-edit
check "cat edit title" "EDIT CATEGORY" "$OUT/10-cat-edit.xml"
check "cat edit budget field" "Monthly budget (optional)" "$OUT/10-cat-edit.xml"
check "cat edit emoji row" "EMOJI" "$OUT/10-cat-edit.xml"
check "cat edit colour row" "COLOUR" "$OUT/10-cat-edit.xml"
tap_text "Monthly budget (optional)" exact || true
sleep 1
adb shell input text "100" || true
sleep 1
kb_off
sleep 1
tap_text "SAVE" exact || true
sleep 2
shot 10b-cats-budget 1
dump_ui 10b-cats-budget
check "food budget progress" "EGP 150 of EGP 100" "$OUT/10b-cats-budget.xml"
check "food over budget tag" "OVER BUDGET" "$OUT/10b-cats-budget.xml"
check "cats totals line" "TOTAL BUDGETS EGP 100" "$OUT/10b-cats-budget.xml"
check "cats totals spent" "SPENT EGP 190" "$OUT/10b-cats-budget.xml"

tap_text "+ NEW CATEGORY" exact || true
sleep 1
dump_ui 11-new-cat
check "new cat title" "NEW CATEGORY" "$OUT/11-new-cat.xml"
tap_text "Category name" exact || true
sleep 1
adb shell input text "Snacks" || true
sleep 1
kb_off
sleep 1
tap_text "🍕" any || true
sleep 1
tap_text "Monthly budget (optional)" exact || true
sleep 1
adb shell input text "50" || true
sleep 1
kb_off
sleep 1
tap_text "SAVE" exact || true
sleep 2
dump_ui 11b-cats-added
check "new cat appears" "Snacks" "$OUT/11b-cats-added.xml"

tap_text "← BACK" exact || true
sleep 2
tap_text "HOME" exact || true
sleep 2
dump_ui 12-home-over
check "home over budget banner" "OVER BUDGET" "$OUT/12-home-over.xml"
check "home weekly spend line" "THIS WEEK" "$OUT/12-home-over.xml"
check "home monthly budget card" "MONTHLY BUDGET" "$OUT/12-home-over.xml"
check "home budget total line" "EGP 190 of EGP 150" "$OUT/12-home-over.xml"
check "home budget over by" "OVER BY EGP 40" "$OUT/12-home-over.xml"

# ---------- 6. goals ----------
tap_text "GOALS" exact || true
sleep 2
shot 13-goals-empty 1
dump_ui 13-goals-empty
check "goals title" "SAVINGS GOALS" "$OUT/13-goals-empty.xml"
check "goals empty state" "No savings goals yet" "$OUT/13-goals-empty.xml"
tap_text "+ NEW GOAL" exact || true
sleep 1
dump_ui 14-new-goal
check "new goal title" "NEW GOAL" "$OUT/14-new-goal.xml"
tap_text "Goal name" exact || true
sleep 1
adb shell input text "Bike" || true
sleep 1
kb_off
sleep 1
tap_text "Target amount" exact || true
sleep 1
adb shell input text "1000" || true
sleep 1
kb_off
sleep 1
tap_text "Deadline YYYY-MM-DD" exact || true
sleep 1
adb shell input text "2027-06-01" || true
sleep 1
kb_off
sleep 1
tap_text "SAVE" exact || true
sleep 2
dump_ui 14b-goal-added
check "goal added" "Bike" "$OUT/14b-goal-added.xml"
check "goal target line" "EGP 0 of EGP 1,000" "$OUT/14b-goal-added.xml"
check "goal deadline line" "By 2027-06-01" "$OUT/14b-goal-added.xml"
check "goal progress zero" "0%" "$OUT/14b-goal-added.xml"
tap_text "ADD MONEY" exact || true
sleep 1
dump_ui 15-add-money
check "add money title" "ADD MONEY TO BIKE" "$OUT/15-add-money.xml"
tap_text "Amount" exact || true
sleep 1
adb shell input text "200" || true
sleep 1
kb_off
sleep 1
tap_text "SAVE" exact || true
sleep 2
shot 15b-goal-funded 1
dump_ui 15b-goal-funded
check "goal saved 200" "EGP 200 of EGP 1,000" "$OUT/15b-goal-funded.xml"
check "goal progress 20" "20%" "$OUT/15b-goal-funded.xml"
check "goal pace line" "to make it" "$OUT/15b-goal-funded.xml"
check "goal days left" "days left" "$OUT/15b-goal-funded.xml"
tap_text "EDIT" exact || true
sleep 1
dump_ui 15c-goal-edit
check "goal edit title" "EDIT GOAL" "$OUT/15c-goal-edit.xml"
clear_field "1000" 6
adb shell input text "1200" || true
sleep 1
kb_off
sleep 1
tap_text "SAVE" exact || true
sleep 2
dump_ui 15d-goal-edited
check "goal edited target" "EGP 200 of EGP 1,200" "$OUT/15d-goal-edited.xml"

# withdraw from goal
tap_text "ADD MONEY" exact || true
sleep 1
dump_ui 15e-goal-withdraw-open
check "goal withdraw chip" "WITHDRAW" "$OUT/15e-goal-withdraw-open.xml"
tap_text "WITHDRAW" exact || true
sleep 1
tap_text "Amount" exact || true
sleep 1
adb shell input text "50" || true
sleep 1
kb_off
sleep 1
tap_text "CONFIRM WITHDRAW" exact || true
sleep 2
dump_ui 15f-goal-withdrawn
check "goal withdrawn 150" "EGP 150 of EGP 1,200" "$OUT/15f-goal-withdrawn.xml"

# over-withdraw blocked
tap_text "ADD MONEY" exact || true
sleep 1
tap_text "WITHDRAW" exact || true
sleep 1
tap_text "Amount" exact || true
sleep 1
adb shell input text "999" || true
sleep 1
kb_off
sleep 1
tap_text "CONFIRM WITHDRAW" exact || true
sleep 1
dump_ui 15g-goal-over-withdraw
check "goal over-withdraw blocked" "Can't withdraw more than saved" "$OUT/15g-goal-over-withdraw.xml"
tap_text "CANCEL" exact || true
sleep 1

# reach the goal
tap_text "ADD MONEY" exact || true
sleep 1
tap_text "Amount" exact || true
sleep 1
adb shell input text "1050" || true
sleep 1
kb_off
sleep 1
tap_text "SAVE" exact || true
sleep 2
dump_ui 15h-goal-reached
check "goal reached badge" "GOAL REACHED" "$OUT/15h-goal-reached.xml"
check "goal reached full" "EGP 1,200 of EGP 1,200" "$OUT/15h-goal-reached.xml"
check "goal reached 100" "100%" "$OUT/15h-goal-reached.xml"

# ---------- 7. owe / owing ----------
tap_text "OWE" exact || true
sleep 2
shot 16-owe-empty 1
dump_ui 16-owe-empty
check "owe title" "OWE &amp; OWING" "$OUT/16-owe-empty.xml"
check "owe owed to me label" "OWED TO ME" "$OUT/16-owe-empty.xml"
check "owe i owe label" "I OWE" "$OUT/16-owe-empty.xml"
check "owe new debt button" "+ NEW DEBT" "$OUT/16-owe-empty.xml"
check "owe empty state" "No debts yet" "$OUT/16-owe-empty.xml"
tap_text "+ NEW DEBT" exact || true
sleep 1
dump_ui 17-new-debt
check "debt dialog title" "NEW DEBT" "$OUT/17-new-debt.xml"
check "debt direction owes_me" "THEY OWE ME" "$OUT/17-new-debt.xml"
check "debt direction i_owe" "I OWE THEM" "$OUT/17-new-debt.xml"
tap_text "Friend's name" exact || true
sleep 1
adb shell input text "Ali" || true
sleep 1
kb_off
sleep 1
tap_text "Amount" exact || true
sleep 1
adb shell input text "100" || true
sleep 1
kb_off
sleep 1
tap_text "Note" exact || true
sleep 1
adb shell input text "Chips" || true
sleep 1
kb_off
sleep 1
tap_text "SAVE" exact || true
sleep 2
dump_ui 17b-debt-added
check "ali listed" "Ali" "$OUT/17b-debt-added.xml"
check "owed to me 100" "EGP 100" "$OUT/17b-debt-added.xml"

tap_text "+ NEW DEBT" exact || true
sleep 1
tap_text "Friend's name" exact || true
sleep 1
adb shell input text "Sara" || true
sleep 1
kb_off
sleep 1
tap_text "Amount" exact || true
sleep 1
adb shell input text "50" || true
sleep 1
kb_off
sleep 1
tap_text "I OWE THEM" exact || true
sleep 1
tap_text "SAVE" exact || true
sleep 2
shot 17c-owe-list 1
dump_ui 17c-owe-list
check "sara listed" "Sara" "$OUT/17c-owe-list.xml"
check "i owe 50" "EGP 50" "$OUT/17c-owe-list.xml"
tap_text "Search people" exact || true
sleep 1
adb shell input text "Sara" || true
sleep 1
kb_off
sleep 1
dump_ui 17d-owe-search
check "owe search finds sara" "Sara" "$OUT/17d-owe-search.xml"
absent "owe search hides ali" 'text="Ali"' "$OUT/17d-owe-search.xml"
clear_field "Sara" 6
sleep 1
kb_off
sleep 1

tap_text "Ali" exact || true
sleep 1
dump_ui 18-person
check "person dialog title" "ALI" "$OUT/18-person.xml"
check "person add payment" "ADD PAYMENT" "$OUT/18-person.xml"
check "person settle up" "SETTLE UP" "$OUT/18-person.xml"
check "person history" "HISTORY" "$OUT/18-person.xml"
check "person debt note" "Chips" "$OUT/18-person.xml"
tap_text "ADD PAYMENT" exact || true
sleep 1
dump_ui 18b-pay-form
check "pay form field" "Payment amount" "$OUT/18b-pay-form.xml"
tap_text "Payment amount" exact || true
sleep 1
adb shell input text "40" || true
sleep 1
kb_off
sleep 1
tap_text "SAVE PAYMENT" exact || true
sleep 2
dump_ui 18c-partial
check "remaining 60" "EGP 60 left" "$OUT/18c-partial.xml"
check "paid history 40" "Paid EGP 40" "$OUT/18c-partial.xml"
check "person paid so far" "PAID SO FAR EGP 40" "$OUT/18c-partial.xml"
tap_text "SETTLE UP" exact || true
sleep 2
dump_ui 18d-settled
check "settled up message" "All settled up." "$OUT/18d-settled.xml"
tap_text "CLOSE" exact || true
sleep 2
dump_ui 18e-owe-after
check "owed to me zero" "EGP 0" "$OUT/18e-owe-after.xml"
absent "ali removed from active" 'text="Ali"' "$OUT/18e-owe-after.xml"
tap_text "Sara" exact || true
sleep 1
dump_ui 18f-person-sara
check "person delete debt button" "DELETE DEBT" "$OUT/18f-person-sara.xml"
check "person edit debt button" "EDIT DEBT" "$OUT/18f-person-sara.xml"
tap_text "EDIT DEBT" exact || true
sleep 1
dump_ui 18f2-edit-debt
check "edit debt title" "EDIT DEBT" "$OUT/18f2-edit-debt.xml"
check "edit debt prefilled 50" "50" "$OUT/18f2-edit-debt.xml"
clear_field "50" 4
adb shell input text "70" || true
sleep 1
kb_off
sleep 1
tap_text "SAVE" exact || true
sleep 2
dump_ui 18f3-debt-edited
check "debt edited 70 left" "EGP 70 left" "$OUT/18f3-debt-edited.xml"
tap_text "DELETE DEBT" exact || true
sleep 1
dump_ui 18g-delete-debt-confirm
check "delete debt confirm" "DELETE THIS DEBT?" "$OUT/18g-delete-debt-confirm.xml"
tap_text "CONFIRM DELETE" exact || true
sleep 2
dump_ui 18h-debt-deleted
check "sara debt deleted settled" "All settled up." "$OUT/18h-debt-deleted.xml"
tap_text "CLOSE" exact || true
sleep 2
dump_ui 18i-owe-after-delete
check "sara removed from owe" "You don't owe anyone right now." "$OUT/18i-owe-after-delete.xml"

# ---------- 8. split bill ----------
tap_text "MORE" exact || true
sleep 2
tap_scroll "SPLIT BILL" 4 || true
sleep 2
shot 19-split 1
dump_ui 19-split
check "split title" "SPLIT BILL" "$OUT/19-split.xml"
check "split total field" "Total amount" "$OUT/19-split.xml"
check "split tip field" "Tip % (default 0)" "$OUT/19-split.xml"
check "split person field" "Add person" "$OUT/19-split.xml"
check "split even chip" "EVEN" "$OUT/19-split.xml"
check "split custom chip" "CUSTOM" "$OUT/19-split.xml"
tap_text "Total amount" exact || true
sleep 1
adb shell input text "100" || true
sleep 1
kb_off
sleep 1
tap_text "Tip % (default 0)" exact || true
sleep 1
adb shell input text "10" || true
sleep 1
kb_off
sleep 1
tap_text "Add person" exact || true
sleep 1
adb shell input text "Omar" || true
sleep 1
kb_off
sleep 1
tap_text "ADD" exact || true
sleep 1
kb_off
sleep 1
tap_text "Add person" exact || true
sleep 1
adb shell input text "Nour" || true
sleep 1
kb_off
sleep 1
tap_text "ADD" exact || true
sleep 1
kb_off
sleep 2
shot 20-split-shares 1
dump_ui 20-split-shares
check "split shows omar" "Omar" "$OUT/20-split-shares.xml"
check "split shows nour" "Nour" "$OUT/20-split-shares.xml"
check "split share 55" "EGP 55" "$OUT/20-split-shares.xml"
check "split total with tip" "EGP 110 total" "$OUT/20-split-shares.xml"
tap_text "CUSTOM" exact || true
sleep 2
dump_ui 20b-split-custom
check "split custom amount label" "Custom amount" "$OUT/20b-split-custom.xml"
check "split left to assign" "LEFT TO ASSIGN EGP 110" "$OUT/20b-split-custom.xml"
tap_scroll "SAVE AS OWED" 4 || true
sleep 1
tap_text "SAVE AS OWED" exact || true
sleep 2
dump_ui 20b2-split-custom-error
check "split custom validation" "Custom amounts must add up to EGP 110" "$OUT/20b2-split-custom-error.xml"
scroll_up
sleep 1
scroll_up
sleep 1
tap_text "EVEN" exact || true
sleep 1
tap_scroll "SAVE AS OWED" 4 || true
sleep 2
dump_ui 20c-split-saved
check "split saved message" "Saved as owed:" "$OUT/20c-split-saved.xml"
tap_text "← BACK" exact || true
sleep 2
tap_text "OWE" exact || true
sleep 2
dump_ui 21-owe-split
check "omar owes" "Omar" "$OUT/21-owe-split.xml"
check "nour owes" "Nour" "$OUT/21-owe-split.xml"
check "owed to me 110" "EGP 110" "$OUT/21-owe-split.xml"

# ---------- 9. automatic allowance ----------
tap_text "MORE" exact || true
sleep 2
tap_scroll "SET UP ALLOWANCE" 4 || true
sleep 1
dump_ui 23-allowance-dialog
check "allowance dialog title" "SET ALLOWANCE" "$OUT/23-allowance-dialog.xml"
check "allowance amount field" "Allowance amount" "$OUT/23-allowance-dialog.xml"
check "allowance day field" "DAY OF MONTH (1-28)" "$OUT/23-allowance-dialog.xml"
tap_text "Allowance amount" exact || true
sleep 1
adb shell input text "200" || true
sleep 1
kb_off
sleep 1
tap_text "SAVE" exact || true
sleep 2
dump_ui 24-allowance-on
check "allowance on line" "EGP 200 every month on day 1" "$OUT/24-allowance-on.xml"
check "allowance next line" "NEXT ON" "$OUT/24-allowance-on.xml"
tap_text "ADD NOW" exact || true
sleep 2
dump_ui 24b-allowance-now
check "allowance add now message" "Allowance added" "$OUT/24b-allowance-now.xml"

# ---------- 10. backup export ----------
tap_scroll "EXPORT BACKUP" 4 || true
sleep 2
adb shell ls /sdcard/Download/Pockets 2>/dev/null | tr -d '\r' > "$OUT/export_ls.txt" || true
if grep -qi "pockets-backup.json" "$OUT/export_ls.txt"; then echo "backup file exported: YES" >> "$OUT/checks.txt"; else echo "backup file exported: NO" >> "$OUT/checks.txt"; fi
dump_ui 26-backup
check "backup exported message" "Exported to Download/Pockets/pockets-backup.json" "$OUT/26-backup.xml"
tap_text "EXPORT CSV" exact || true
sleep 2
adb shell ls /sdcard/Download/Pockets 2>/dev/null | tr -d '\r' > "$OUT/export_csv_ls.txt" || true
if grep -qi "pockets-transactions.csv" "$OUT/export_csv_ls.txt"; then echo "csv file exported: YES" >> "$OUT/checks.txt"; else echo "csv file exported: NO" >> "$OUT/checks.txt"; fi
dump_ui 26b-csv
check "csv exported message" "CSV saved to Download/Pockets/pockets-transactions.csv" "$OUT/26b-csv.xml"

# allowance txn landed in money
tap_text "MONEY" exact || true
sleep 2
dump_ui 25-money-allowance
check "allowance txn appears" "Monthly allowance" "$OUT/25-money-allowance.xml"
check "allowance amount 200" "+EGP 200" "$OUT/25-money-allowance.xml"

# ---------- 11. settings and clear ----------
tap_text "MORE" exact || true
sleep 2
tap_scroll "SETTINGS" 4 || true
sleep 2
dump_ui 27-settings
check "settings title" "SETTINGS" "$OUT/27-settings.xml"
check "settings name value" "Ace" "$OUT/27-settings.xml"
check "settings currency value" "EGP" "$OUT/27-settings.xml"
check "settings save profile" "SAVE PROFILE" "$OUT/27-settings.xml"
scroll_down
sleep 1
dump_ui 27b-settings-data
check "settings data card" "DATA" "$OUT/27b-settings-data.xml"
check "settings clear data button" "CLEAR ALL DATA" "$OUT/27b-settings-data.xml"
check "settings version" "POCKETS v1.4" "$OUT/27b-settings-data.xml"
tap_text "CLEAR ALL DATA" exact || true
sleep 1
dump_ui 28-clear-confirm
check "clear confirm title" "CLEAR ALL DATA?" "$OUT/28-clear-confirm.xml"
tap_text "CLEAR EVERYTHING" exact || true
sleep 2
shot 29-onboarding-again 1
dump_ui 29-onboarding-again
check "back to onboarding" "MONEY, SORTED." "$OUT/29-onboarding-again.xml"
tap_text "Your name" exact || true
sleep 1
adb shell input text "Ace" || true
sleep 1
kb_off
sleep 1
tap_text "START" exact || true
sleep 2
dump_ui 30-home-reset
check "home reset empty" "No transactions yet" "$OUT/30-home-reset.xml"
check "home reset balance" "EGP 0" "$OUT/30-home-reset.xml"

# ---------- 12. backup import restores ----------
tap_text "MORE" exact || true
sleep 2
tap_scroll "IMPORT BACKUP" 5 || true
sleep 2
dump_ui 31-imported
check "import restored message" "Backup restored" "$OUT/31-imported.xml"
tap_text "HOME" exact || true
sleep 2
shot 32-home-restored 1
dump_ui 32-home-restored
check "restored balance 710" "EGP 710" "$OUT/32-home-restored.xml"
check "restored spent 190" "EGP 190" "$OUT/32-home-restored.xml"

# ---------- 13. duplicate transaction ----------
tap_text "MONEY" exact || true
sleep 2
dump_ui 33-money-restored
check "money restored count" "5 shown" "$OUT/33-money-restored.xml"
tap_text "Monthly allowance" exact || true
sleep 1
dump_ui 34-edit-duplicate
check "duplicate button" "DUPLICATE" "$OUT/34-edit-duplicate.xml"
tap_text "DUPLICATE" exact || true
sleep 2
dump_ui 35-duplicated
check "duplicate added" "6 shown" "$OUT/35-duplicated.xml"
tap_text "Monthly allowance" exact || true
sleep 1
tap_text "DELETE" exact || true
sleep 1
tap_text "CONFIRM DELETE" exact || true
sleep 2
dump_ui 38-after-dup-delete
check "duplicate removed" "5 shown" "$OUT/38-after-dup-delete.xml"

# ---------- 14. recurring bills ----------
tap_text "MORE" exact || true
sleep 2
tap_scroll "RECURRING BILLS" 4 || true
sleep 2
shot 40-recurring 1
dump_ui 40-recurring
check "recurring title" "RECURRING BILLS" "$OUT/40-recurring.xml"
check "recurring empty" "No recurring bills yet" "$OUT/40-recurring.xml"
tap_text "+ NEW BILL" exact || true
sleep 1
dump_ui 41-new-bill
check "new bill title" "NEW RECURRING BILL" "$OUT/41-new-bill.xml"
check "bill name field" "Bill name" "$OUT/41-new-bill.xml"
check "bill amount field" "Amount" "$OUT/41-new-bill.xml"
check "bill day field" "Day of month (1-28)" "$OUT/41-new-bill.xml"
check "bill kind expense" "EXPENSE" "$OUT/41-new-bill.xml"
check "bill kind income" "INCOME" "$OUT/41-new-bill.xml"
tap_text "Bill name" exact || true
sleep 1
adb shell input text "Data" || true
sleep 1
kb_off
sleep 1
tap_text "Amount" exact || true
sleep 1
adb shell input text "50" || true
sleep 1
kb_off
sleep 1
tap_text "Day of month (1-28)" exact || true
sleep 1
adb shell input text "1" || true
sleep 1
kb_off
sleep 1
tap_text "SAVE" exact || true
sleep 2
dump_ui 42-bill-added
check "bill added" "Data" "$OUT/42-bill-added.xml"
check "bill line" "EGP 50 · day 1" "$OUT/42-bill-added.xml"
tap_text "← BACK" exact || true
sleep 2
tap_text "MONEY" exact || true
sleep 2
dump_ui 43-bill-posted
check "bill txn posted" "Data" "$OUT/43-bill-posted.xml"
check "bill txn count" "6 shown" "$OUT/43-bill-posted.xml"
tap_text "MORE" exact || true
sleep 2
tap_scroll "RECURRING BILLS" 4 || true
sleep 2
dump_ui 44-recurring-list
check "recurring bill listed" "Data" "$OUT/44-recurring-list.xml"
tap_text "DELETE" exact || true
sleep 1
dump_ui 45-bill-delete-confirm
check "bill delete confirm" "DELETE THIS BILL?" "$OUT/45-bill-delete-confirm.xml"
tap_text "CONFIRM DELETE" exact || true
sleep 2
dump_ui 46-bill-deleted
check "bill deleted empty" "No recurring bills yet" "$OUT/46-bill-deleted.xml"
tap_text "← BACK" exact || true
sleep 2


# ---------- 15. v1.4 ----------
TODAY=$(date +%Y-%m-%d)
LMDATE=$(date -d "-1 month" +%Y-%m-15)
PASTD=$(date -d "-5 days" +%Y-%m-%d)
MSHOT=$(date +%b | tr 'a-z' 'A-Z')
NMSHOT=$(date -d "+1 month" +%b | tr 'a-z' 'A-Z')

tap_text "HOME" exact || true
sleep 2
dump_ui 50-home14
check "home compare label" "VS LAST MONTH" "$OUT/50-home14.xml"
check "home compare new" "NEW" "$OUT/50-home14.xml"
scroll_down
sleep 1
dump_ui 50-home14b
scroll_down
sleep 1
dump_ui 50-home14c
scroll_top
sleep 1
check_any "home top category label" "TOP CATEGORY:" "$OUT/50-home14.xml" "$OUT/50-home14b.xml" "$OUT/50-home14c.xml"
check_any "home top category food" "Food · EGP 200" "$OUT/50-home14.xml" "$OUT/50-home14b.xml" "$OUT/50-home14c.xml"

# last month expense -> compare percent
tap_text "+ EXPENSE" exact || true
sleep 1
tap_text "Amount" exact || true
sleep 1
adb shell input text "100" || true
sleep 1
kb_off
sleep 1
tap_text "Note" exact || true
sleep 1
adb shell input text "OldRent" || true
sleep 1
kb_off
sleep 1
clear_field "$TODAY" 12
sleep 1
adb shell input text "$LMDATE" || true
sleep 1
kb_off
sleep 1
tap_text "SAVE" exact || true
sleep 2
dump_ui 50b-home-compare
check "home compare percent" "+140%" "$OUT/50b-home-compare.xml"
scroll_down
sleep 1
dump_ui 50b-home-compare-b
scroll_down
sleep 1
dump_ui 50b-home-compare-c
scroll_top
sleep 1
check_any "home last month now 100" "Last month: EGP 100" "$OUT/50b-home-compare.xml" "$OUT/50b-home-compare-b.xml" "$OUT/50b-home-compare-c.xml"

# recent quick-fill chips
tap_text "+ EXPENSE" exact || true
sleep 1
dump_ui 50c-recent
check "recent chips label" "RECENT" "$OUT/50c-recent.xml"
check "recent chip lunch" "Lunch" "$OUT/50c-recent.xml"
tap_text "Skins" exact || true
sleep 1
dump_ui 50d-recent-filled
check "recent chip fills amount" "40" "$OUT/50d-recent-filled.xml"
tap_text "SAVE" exact || true
sleep 2
dump_ui 50e-recent-saved
check "recent chip saved balance" "EGP 520" "$OUT/50e-recent-saved.xml"

# goals quick chips + deadline passed
tap_text "GOALS" exact || true
sleep 2
tap_text "ADD MONEY" exact || true
sleep 1
dump_ui 51-addmoney-quick
check "add money quick chips" "QUICK" "$OUT/51-addmoney-quick.xml"
tap_text "100" exact || true
sleep 1
tap_text "SAVE" exact || true
sleep 2
dump_ui 51b-goal-quick
check "goal quick chip adds" "EGP 1,300 of EGP 1,200" "$OUT/51b-goal-quick.xml"
tap_text "+ NEW GOAL" exact || true
sleep 1
tap_text "Goal name" exact || true
sleep 1
adb shell input text "Exam" || true
sleep 1
kb_off
sleep 1
tap_text "Target amount" exact || true
sleep 1
adb shell input text "100" || true
sleep 1
kb_off
sleep 1
tap_text "Deadline YYYY-MM-DD" exact || true
sleep 1
adb shell input text "$PASTD" || true
sleep 1
kb_off
sleep 1
tap_text "SAVE" exact || true
sleep 2
dump_ui 51c-goal-past
check "goal added exam" "Exam" "$OUT/51c-goal-past.xml"
check "goal deadline passed" "DEADLINE PASSED" "$OUT/51c-goal-past.xml"

# owe undo payment + newest first
tap_text "OWE" exact || true
sleep 2
tap_text "Omar" exact || true
sleep 1
tap_text "ADD PAYMENT" exact || true
sleep 1
tap_text "Payment amount" exact || true
sleep 1
adb shell input text "20" || true
sleep 1
kb_off
sleep 1
tap_text "SAVE PAYMENT" exact || true
sleep 2
dump_ui 52-owe-pay1
check "owe pay 20 remaining" "EGP 35 left" "$OUT/52-owe-pay1.xml"
check "undo payment button" "UNDO" "$OUT/52-owe-pay1.xml"
tap_text "ADD PAYMENT" exact || true
sleep 1
tap_text "Payment amount" exact || true
sleep 1
adb shell input text "15" || true
sleep 1
kb_off
sleep 1
tap_text "SAVE PAYMENT" exact || true
sleep 2
dump_ui 52b-owe-pay2
check "second pay remaining" "EGP 20 left" "$OUT/52b-owe-pay2.xml"
order_check_sub "pay history newest first" "Paid EGP 15" "Paid EGP 20" "$OUT/52b-owe-pay2.xml"
tap_text "UNDO" exact || true
sleep 2
dump_ui 52c-owe-undo1
check "undo removes newest pay" "EGP 35 left" "$OUT/52c-owe-undo1.xml"
absent "undo newest pay gone" "Paid EGP 15" "$OUT/52c-owe-undo1.xml"
check "older pay remains" "Paid EGP 20" "$OUT/52c-owe-undo1.xml"
tap_text "UNDO" exact || true
sleep 2
dump_ui 52d-owe-undo2
check "undo restores full debt" "EGP 55 left" "$OUT/52d-owe-undo2.xml"
absent "undo all pays gone" "Paid EGP" "$OUT/52d-owe-undo2.xml"
tap_text "CLOSE" exact || true
sleep 1

# bills post now + next label
tap_text "MORE" exact || true
sleep 2
tap_scroll "RECURRING BILLS" 4 || true
sleep 2
tap_text "+ NEW BILL" exact || true
sleep 1
tap_text "Bill name" exact || true
sleep 1
adb shell input text "Net" || true
sleep 1
kb_off
sleep 1
tap_text "Amount" exact || true
sleep 1
adb shell input text "120" || true
sleep 1
kb_off
sleep 1
tap_text "Day of month (1-28)" exact || true
sleep 1
adb shell input text "28" || true
sleep 1
kb_off
sleep 1
tap_text "SAVE" exact || true
sleep 2
dump_ui 53-bill-next
check "bill next label" "next $MSHOT 28" "$OUT/53-bill-next.xml"
check "bill post now button" "POST NOW" "$OUT/53-bill-next.xml"
tap_text "POST NOW" exact || true
sleep 2
tap_text "← BACK" exact || true
sleep 2
tap_text "MONEY" exact || true
sleep 2
dump_ui 54-money-net
check "bill post now adds txn" "Net" "$OUT/54-money-net.xml"
check "bill post now amount" "-EGP 120" "$OUT/54-money-net.xml"
tap_text "MORE" exact || true
sleep 2
tap_scroll "RECURRING BILLS" 4 || true
sleep 2
dump_ui 54b-bill-posted-next
check "bill next after post" "next $NMSHOT 28" "$OUT/54b-bill-posted-next.xml"
tap_text "DELETE" exact || true
sleep 1
tap_text "CONFIRM DELETE" exact || true
sleep 2
tap_text "← BACK" exact || true
sleep 2
tap_scroll "SETTINGS" 4 || true
sleep 2
scroll_down
sleep 1
dump_ui 55-settings14
check "settings version 1.4" "POCKETS v1.4" "$OUT/55-settings14.xml"

# ---------- logs ----------
adb logcat -d | grep -i "FATAL EXCEPTION" > "$OUT/crash.txt" || true
adb logcat -d > "$OUT/logcat.txt" || true
PID=$(adb shell pidof "$PKG" | tr -d '\r' || true)
echo "pid: $PID" > "$OUT/pid.txt"
if [ -n "$PID" ]; then echo "app alive at end: YES" >> "$OUT/checks.txt"; else echo "app alive at end: NO" >> "$OUT/checks.txt"; fi
if [ -s "$OUT/crash.txt" ]; then echo "crash: YES" >> "$OUT/checks.txt"; else echo "crash: NO" >> "$OUT/checks.txt"; fi
echo "--- checks ---"
cat "$OUT/checks.txt" || true
echo "--- taps ---"
cat "$OUT/taps.txt" || true
if [ -s "$OUT/crash.txt" ]; then exit 1; fi
exit 0
