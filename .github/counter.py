"""How much has the page in the browser loaded this month? Reads what web/player/resources/count.mjs has GitHub count, writes it into the notes of the release
"counter", and opens an issue, which GitHub sends to the owner by mail, when a month comes near the limit. See docs/WEB.md, "How much is loaded"."""
import datetime, json, os, pathlib, subprocess, sys, tempfile

REPO, TAG, EACH = os.environ['GITHUB_REPOSITORY'], 'counter', 0.01  # gigabytes for each time that a file was fetched
LIMIT, WORDS = 100, (50, 80)
TITLE = 'Counter of the page in the browser (nothing to download)'
NOTES = """Not a version of StoreScore. For about every 10 MB that the page loads it asks for the tiny file of the month, and GitHub counts how often. So the project sees how near a month comes to the 100 GB that GitHub Pages asks its projects to stay below. Who it was, nobody learns. [More](https://github.com/{repo}/blob/main/docs/WEB.md#how-much-is-loaded)

<div dir="rtl">זו לא גרסה של StoreScore. הדף מבקש את הקובץ הקטן של החודש פעם אחת לכל 10MB בערך שהוא טוען, ו־GitHub סופר כמה פעמים. כך רואים כמה החודש קרוב ל־100GB, הגבול ש־GitHub Pages מבקש לא לעבור. מי היו המבקרים, אף אחד לא יודע.</div>

| | GB |
|---|---|
{rows}

{day}"""
ISSUE = """In {month} the page in the browser has loaded about **{gb:.0f} GB**. GitHub Pages asks its projects to stay below {limit} GB a month.

Nothing stops at that moment. But GitHub says that beyond its limit it may write, or may not be able to serve the page. What helps is to move the recordings elsewhere, which is most of what is loaded: `packs` in `web/ui/resources/page.mjs` is the only place that knows where they are. The app and the program for computers have nothing to do with this.

<div dir="rtl">

**בחודש {month} הדף בדפדפן טען בערך {gb:.0f}GB.** GitHub Pages מבקש לא לעבור {limit}GB בחודש.

שום דבר לא נעצר ברגע הזה, אבל GitHub כותב שמעבר לגבול הוא עשוי לפנות, או לא להצליח להציג את הדף. מה שעוזר הוא להעביר את ההקלטות למקום אחר, כי הן רוב מה שנטען. האפליקציה בטלפון והתוכנה במחשב לא קשורות לזה.

</div>"""


def gh(*args, may_fail=False):
    r = subprocess.run(['gh', *args], capture_output=True, text=True)
    if r.returncode and not may_fail: sys.exit(f"gh {' '.join(args)[:200]}: {r.stderr}")
    return r.stdout if r.returncode == 0 else None


today = datetime.datetime.now(datetime.timezone.utc).date(); month = f'{today:%Y-%m}'
# A year ahead: where nothing happens in a project for sixty days, GitHub stops what runs by the clock.
ahead = [f'{today.year + (today.month - 1 + i) // 12}-{(today.month - 1 + i) % 12 + 1:02}' for i in range(12)]
if gh('api', f'repos/{REPO}/releases/tags/{TAG}', may_fail=True) is None:
    gh('release', 'create', TAG, '--repo', REPO, '--prerelease', '--latest=false', '--title', TITLE, '--notes', 'Being set up.')
release = json.loads(gh('api', f'repos/{REPO}/releases/tags/{TAG}'))
there = {a['name'][:-4]: a['download_count'] * EACH for a in json.loads(gh('api', f'repos/{REPO}/releases/{release["id"]}/assets?per_page=100'))}
with tempfile.TemporaryDirectory() as d:
    new = [pathlib.Path(d, m + '.txt') for m in ahead if m not in there]
    for f in new: f.write_text(f'Nothing to see. The page of StoreScore asks for this file about every 10 MB that it loads in {f.stem}.\n')
    if new: gh('release', 'upload', TAG, *map(str, new), '--repo', REPO)
rows = [f'| {m} | {gb:.1f} |' for m, gb in sorted(there.items(), reverse=True) if m <= month] or [f'| {month} | 0.0 |']
print('\n'.join(rows))
gh('release', 'edit', TAG, '--repo', REPO, '--notes', NOTES.format(repo=REPO, rows='\n'.join(rows), day=f'{today}'))

gb = there.get(month, 0)
for step in (w for w in WORDS if gb >= w):
    title = f'The page in the browser has loaded {step} GB in {month}'
    known = json.loads(gh('api', f'repos/{REPO}/issues?state=all&creator=github-actions[bot]&per_page=100'))
    if title in (i['title'] for i in known): continue
    gh('issue', 'create', '--repo', REPO, '--title', title, '--assignee', os.environ['GITHUB_REPOSITORY_OWNER'], '--body', ISSUE.format(month=month, gb=gb, limit=LIMIT))
    print(f'said that it is more than {step} GB')
