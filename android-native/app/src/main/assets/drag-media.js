((fx, fy, gifs) => {
    const x = fx * innerWidth, y = fy * innerHeight;
    const nodes = document.elementsFromPoint(x, y);
    const media = 'img,video,picture,source';
    const link = nodes.map(n => n.closest('a[href]')).find(Boolean);
    const detail = link && /^\/(gifs|stickers)\/[^/]+\/?$/.test(link.pathname) ? link.href : '';
    const item = nodes.find(n => n.matches(media));
    const root = detail ? link : item || link;
    if (!root) return [];
    const sources = new Set();
    function add(url) {
        if (!url) return;
        try {
            const address = new URL(url, location.href);
            const embedded = address.searchParams.get('url');
            if (embedded && /^https:\/\//.test(embedded)) sources.add(embedded);
            if (!gifs || !address.href.startsWith('data:')) sources.add(address.href);
        } catch (_) {}
    }
    const elements = root.matches('img,video') ? [root] : [];
    elements.push(...root.querySelectorAll(media));
    for (const el of elements) {
        [el.dataset.original, el.currentSrc, el.src, el.dataset.src, el.poster].forEach(add);
        if (el.srcset && !el.srcset.startsWith('data:'))
            el.srcset.split(',').forEach(entry => add(entry.trim().split(/\s+/)[0]));
    }
    if (!gifs) return [detail, ...sources];
    // KLIPY assigns independent filenames to the poster, video and each animation.
    // Match only the media directory of the touched card, never another suggestion.
    const originals = new Set();
    const directories = new Set();
    for (const address of sources) {
        const dir = address.match(/\/ii\/[a-f0-9]{32}\/[a-f0-9]{2}\/[a-f0-9]{2}\//i);
        if (dir) directories.add(dir[0]);
    }
    if (directories.size) {
        for (const script of document.scripts) {
            if (script.src) continue;
            const content = script.textContent;
            for (const dir of directories) {
                if (!content.includes(dir)) continue;
                const paths = content.match(/https:\/\/[a-z0-9.-]+\.klipy\.com\/ii\/[a-z0-9/_.-]+\.(?:webp|gif)\b/gi) || [];
                for (const path of paths) if (path.includes(dir)) originals.add(path);
            }
        }
    }
    const playable = [...sources].filter(url => /\.(gif|webp)(\?|$)/i.test(url));
    const candidates = new Set([...originals, ...playable, ...sources]);
    return [detail, ...[...candidates].slice(0, 20)];
})
