#!/usr/bin/env python3
"""Sorts and renumbers songs.txt, then puts the same list inside index.html and refreshes sw.js.

Run after any edit to songs.txt:  python3 tools/release.py
Add a song with the header        @@ 0|G|0|Title     (letter = English sound; number and id are filled in)
Never change the third field, the permanent id: saved lists on people's phones follow it.
"""
import base64, datetime, hashlib, os, re, subprocess, sys

V = dict(zip('അആഇഈഉഊഋഎഏഐഒഓഔ', 'a a i i u u ri e e ai o o au'.split()))
S = dict(zip('ാിീുൂൃെേൈൊോൌൗ', 'a i i u u ri e e ai o o au au'.split()))
C = dict(zip('കഖഗഘങചഛജഝഞടഠഡഢണതഥദധനപഫബഭമയരറലളഴവശഷസഹ',
  'k kh g gh ng ch ch j jh nj t t d dh n th th d dh n p ph b bh m y r r l l zh v sh sh s h'.split()))
Z = {'ൻ': 'n', 'ൺ': 'n', 'ർ': 'r', 'ൽ': 'l', 'ൾ': 'l', 'ം': 'm'}

def sound(title, letter):
    s = re.sub('[\u200b-\u200d]', '', title).lower()
    if letter == 'C': s = s.replace('ക്ര', 'ch\u0001')
    s = s.replace('മ്പ', 'മ്ബ').replace('ങ്ങ', 'ങ').replace('ഞ്ഞ', 'ഞ')
    o, i = '', 0
    while i < len(s):
        c = s[i]; n = s[i+1] if i+1 < len(s) else ''
        if c == '\u0001':
            o += 'r'
            if n in S and n: o += S[n]; i += 1
        elif c in C:
            o += C[c]
            if n == '്':
                i += 1
                if not (i+1 < len(s) and s[i+1] in C): o += 'u'
            elif n and n in S: o += S[n]; i += 1
            else: o += 'a'
        elif c in V: o += V[c]
        elif c in Z: o += Z[c]
        elif c == ' ' or c.isascii() and c.isalnum(): o += c
        i += 1
    return re.sub(r'([a-z])\1+', r'\1', re.sub(' +', ' ', o)).strip()

def now():
    return datetime.datetime.now(datetime.timezone(datetime.timedelta(hours=5.5)))

def stamp():
    """Build number of the page. The Android app takes a page only when this has gone up."""
    return now().strftime('%Y%m%d%H%M')

def need(ok, why):
    """Stops the release. Not an assert, because Python can be run with those switched off."""
    if not ok:
        raise ValueError(why)

def key_file():
    here = os.path.dirname(os.path.abspath(__file__))
    return os.environ.get('CAROL_UPDATE_KEY') or os.path.join(here, '..', 'android', 'key', 'update-key.pem')

def finish(page):
    """New build number, a security policy that allows only this page's own scripts, and a signature for the Android app."""
    page = re.sub(r'<!--sig:[0-9a-f]+-->\s*$', '', page).rstrip() + '\n'
    page, k = re.subn(r'(<meta name="app-build" content=")\d*', lambda m: m.group(1) + stamp(), page)
    need(k == 1, 'app-build tag missing')
    runs = re.findall(r'<script>(.*?)</script>', page, re.S)
    need(len(runs) + 1 == len(re.findall(r'<script\b', page, re.I)), 'unexpected script tag')
    looks = re.findall(r'<style>(.*?)</style>', page, re.S)
    need(len(looks) == len(re.findall(r'<style\b', page, re.I)), 'unexpected style tag')
    need(not re.search(r'<[^<>]*\s(style|on[a-z]+)\s*=', re.sub(r'<script\b.*?</script>', '', page, flags=re.S)), 'inline style or handler: use a class or script')
    def allow(parts):
        return ' '.join("'sha256-%s'" % base64.b64encode(hashlib.sha256(x.encode()).digest()).decode() for x in parts)
    code = re.search(r"const COUNTER='([^']*)'", page)
    need(code and re.fullmatch('[a-z0-9-]*', code.group(1)), 'bad counter code')
    counter = ' https://%s.goatcounter.com/count' % code.group(1) if code.group(1) else ''
    policy = ("default-src 'none'; script-src %s; style-src %s; font-src data:; img-src 'self' data:%s; "
              "connect-src https://paulalexpax.github.io/bakerdale-carols/; manifest-src 'self'; worker-src 'self'; "
              "base-uri 'none'; form-action 'none'; object-src 'none'" % (allow(runs), allow(looks), counter))
    page, k = re.subn(r'(<meta http-equiv="Content-Security-Policy" content=")[^"]*', lambda m: m.group(1) + policy, page)
    need(k == 1, 'security policy tag missing')
    if not os.path.exists(key_file()):
        print('WARNING: update key not found. The website will work, but the Android app will not take this page.')
        return page
    sig = subprocess.run(['openssl', 'dgst', '-sha256', '-sign', key_file()], input=page.encode(), capture_output=True, check=True).stdout
    return page + '<!--sig:%s-->\n' % sig.hex()

def tidy(text, version=None):
    text = text.strip()
    need('<' not in text, 'songs.txt must not contain the < sign')
    need(not re.search('[\x00-\x08\x0b-\x1f\x7f\u202a-\u202e\u2066-\u2069]', text), 'songs.txt contains a hidden control character')
    old = re.match(r'#v (\d{10})\n', text)
    body = re.sub(r'\n#end$', '', text[old.end():] if old else text)
    songs = []
    for part in re.split(r'(?m)^@@ ', body)[1:]:
        head, _, words = part.partition('\n')
        m = re.fullmatch(r'\d{1,4}\|([A-Z])\|(\d{1,6})\|([^|\t]{1,200})', head)
        need(m, 'bad song header: @@ ' + head)
        letter, sid, title = m.groups()
        lines = words.strip('\n').split('\n')
        need(words.strip() and len(lines) <= 400 and max(map(len, lines)) <= 400, 'song empty or too long: ' + title)
        songs.append([letter, int(sid), title.strip(), words.strip('\n')])
    top = max(s[1] for s in songs)
    for s in songs:
        if not s[1]: top += 1; s[1] = top
    need(len({s[1] for s in songs}) == len(songs), 'two songs have the same id')
    need(50 <= len(songs) <= 1000, 'expected 50 to 1000 songs, found %d' % len(songs))
    songs.sort(key=lambda s: (s[0], sound(s[2], s[0]), s[1]))
    if not version:
        day = now().strftime('%Y%m%d')
        version = str(max(int(day + '01'), int(old.group(1)) + 1 if old else 0))
    return '#v %s\n' % version + '\n\n'.join('@@ %d|%s|%d|%s\n%s' % (n, s[0], s[1], s[2], s[3]) for n, s in enumerate(songs, 1)) + '\n#end\n'

if __name__ == '__main__':
    os.chdir(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..'))
    text = tidy(open('songs.txt', encoding='utf8').read())
    open('songs.txt', 'w', encoding='utf8').write(text)
    page = open('index.html', encoding='utf8').read()
    a = page.index('<script type="text/plain" id="data">\n') + len('<script type="text/plain" id="data">\n')
    page = page[:a] + text + page[page.index('</script>', a):]
    page = finish(page)
    open('index.html', 'w', encoding='utf8').write(page)
    sw = open('sw.js').read()
    open('sw.js', 'w').write(re.sub(r"carol-[0-9a-f]{10}", 'carol-' + hashlib.sha1(page.encode()).hexdigest()[:10], sw, count=1))
    print(text.split('\n', 1)[0], text.count('\n@@ '), 'songs')
