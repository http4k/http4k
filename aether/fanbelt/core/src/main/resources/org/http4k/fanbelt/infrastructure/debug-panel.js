(() => {
    const name = 'fanbelt-debug-panel';
    const colour = '#d63384';
    const isElement = node => node.nodeType === Node.ELEMENT_NODE;

    // Outside body, so the observer never sees the panel's own changes.
    const panel = document.createElement('div');
    panel.id = name;
    panel.style.cssText = 'position:fixed;inset:0;pointer-events:none;z-index:2147483647';

    const badge = document.createElement('button');
    badge.type = 'button';
    badge.title = 'Fanbelt debug panel: click to turn on or off';
    badge.style.cssText = 'position:fixed;right:8px;bottom:8px;pointer-events:auto;cursor:pointer;border:0;border-radius:4px;padding:4px 8px;font:12px monospace;color:#fff';
    panel.append(badge);
    document.documentElement.append(panel);

    let on = localStorage.getItem(name) !== 'off';
    let pushes = 0;

    const show = () => {
        badge.textContent = on ? `fanbelt: ${pushes} ${pushes === 1 ? 'push' : 'pushes'}` : 'fanbelt: off';
        badge.style.background = on ? colour : '#6c757d';
    };

    const outline = box => {
        const div = document.createElement('div');
        div.style.cssText = `position:fixed;box-sizing:border-box;border:2px solid ${colour};background:${colour}22;left:${box.left}px;top:${box.top}px;width:${box.width}px;height:${box.height}px`;
        return div;
    };

    // Measure every element before drawing any outline, so the browser lays the page out once.
    const flash = elements => {
        const outlines = elements.map(element => element.getBoundingClientRect()).map(outline);
        panel.append(...outlines);
        outlines.forEach(div => div.animate([{opacity: 1}, {opacity: 0}], {duration: 800, easing: 'ease-in'}).onfinish = () => div.remove());
    };

    // The morph moves unchanged elements back into place, which reads as an addition. Elements already seen are moves.
    let known = new WeakSet();
    const remember = element => [element, ...element.querySelectorAll('*')].forEach(each => known.add(each));
    const isNew = node => isElement(node) && !known.has(node);

    const changedBy = mutation => {
        const target = isElement(mutation.target) ? mutation.target : mutation.target.parentElement;
        if (!target || target === document.body) return [];
        if (mutation.type === 'characterData') return [target];
        const added = [...mutation.addedNodes];
        const fresh = added.filter(isNew);
        if (fresh.length > 0) return fresh;
        const contentChanged = added.some(node => node.nodeType === Node.TEXT_NODE) || [...mutation.removedNodes].some(node => !node.isConnected);
        return contentChanged ? [target] : [];
    };

    const observer = new MutationObserver(mutations => {
        const changed = [...new Set(mutations.flatMap(changedBy))].filter(element => element.isConnected);
        mutations.flatMap(mutation => [...mutation.addedNodes]).filter(isNew).forEach(remember);
        if (changed.length === 0) return;
        pushes++;
        flash(changed);
        show();
    });

    const watch = () => {
        if (!on) return observer.disconnect();
        known = new WeakSet();
        remember(document.body);
        observer.observe(document.body, {childList: true, characterData: true, subtree: true});
    };

    badge.addEventListener('click', () => {
        on = !on;
        localStorage.setItem(name, on ? 'on' : 'off');
        watch();
        show();
    });

    show();
    watch();
})();
