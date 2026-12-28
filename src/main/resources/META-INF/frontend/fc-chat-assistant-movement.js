/*-
 * #%L
 * Chat Assistant Add-on
 * %%
 * Copyright (C) 2023 - 2026 Flowing Code
 * %%
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * 
 *      http://www.apache.org/licenses/LICENSE-2.0
 * 
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 * #L%
 */
// The root element (<animated-fab>) has no backing web component, so register a minimal custom
// element whose disconnectedCallback runs the teardown callbacks that the movement and resize
// modules push onto root.__fcCleanups. Without an upgraded element the browser never fires
// disconnectedCallback, leaving the window/observer listeners uncleaned and the init guards set.
if (!customElements.get('animated-fab')) {
    customElements.define('animated-fab', class extends HTMLElement {
        // Flow derives the insertion reference for a new child from the DOM sibling that follows the
        // preceding state-tree child (SimpleElementBindingStrategy#addChildren). While
        // fcChatAssistantPortalFab keeps the FAB wrapper lifted into <body>, that lookup can yield a
        // <body>-level node, and insertBefore would then throw NotFoundError. Appending instead is
        // the right fallback: a reference outside this element marks no position within it.
        insertBefore(node, reference) {
            if (reference && reference.parentNode !== this) {
                return super.appendChild(node);
            }
            return super.insertBefore(node, reference);
        }

        disconnectedCallback() {
            (this.__fcCleanups || []).forEach(fn => {
                try {
                    fn();
                } catch (e) {
                    // keep running the remaining teardown callbacks
                }
            });
            this.__fcCleanups = [];
        }
    });
}

// Lifts the FAB wrapper to <body> while it is anchored to the viewport, so its position:fixed
// resolves against the viewport rather than an ancestor containing block. Any ancestor with
// transform/filter/backdrop-filter/perspective/contain/will-change (e.g. Aura's AppLayout navbar)
// would otherwise trap the wrapper. Inside a shadow root the wrapper stays in place, as the portal
// would strip its scoped styles, so such an ancestor can still trap it there. When it is not
// anchored, the wrapper is returned to its home slot so position:absolute stays relative to its
// container. A hidden host keeps the wrapper home, where it is hidden along with the host.
// Idempotent.
window.fcChatAssistantPortalFab = (item, anchored) => {
    if (anchored && !item.__fcRoot?.hidden
            && (item.__fcHome ? item.__fcHome.parent : item.parentNode)?.getRootNode() === document) {
        if (item.parentNode !== document.body) {
            // Remember where the wrapper lived so it can be put back on teardown / un-anchor.
            item.__fcHome = item.__fcHome || { parent: item.parentNode, next: item.nextSibling };
            document.body.appendChild(item);
        }
    } else if (item.parentNode === document.body) {
        fcChatAssistantRestoreFab(item);
    }
};

// Returns the wrapper to its recorded home slot (falling back to appendChild if the recorded next
// sibling is gone), so a detached host takes the wrapper with it instead of leaking it in <body>.
function fcChatAssistantRestoreFab(item) {
    const home = item.__fcHome;
    if (home && home.parent) {
        if (home.next && home.next.parentNode === home.parent) {
            home.parent.insertBefore(item, home.next);
        } else {
            home.parent.appendChild(item);
        }
    }
    item.__fcHome = null;
}

// Resolves the FAB's rendered size, falling back to the offset/CSS size when the element has not
// been laid out yet (getBoundingClientRect returns 0 before the first layout pass).
function fcChatAssistantSize(fab) {
    const rect = fab.getBoundingClientRect();
    const width = rect.width || fab.offsetWidth || parseFloat(fab.style.width) || 0;
    const height = rect.height || fab.offsetHeight || parseFloat(fab.style.height) || 0;
    return { width, height };
}

// Returns the box the FAB is positioned against: the viewport when fixed, otherwise its offset
// parent (e.g. a containing div). The right/bottom offsets are relative to this box.
function fcChatAssistantBounds(item) {
    if (getComputedStyle(item).position === 'fixed' || !item.offsetParent) {
        return { width: window.innerWidth, height: window.innerHeight };
    }
    const rect = item.offsetParent.getBoundingClientRect();
    return { width: rect.width, height: rect.height };
}

// Computes the FAB's position, expressed as right/bottom offsets, for the given corner.
function fcChatAssistantCornerPosition(item, fab, corner, margin) {
    const size = fcChatAssistantSize(fab);
    const bounds = fcChatAssistantBounds(item);
    const right = margin;
    const bottom = margin;
    const left = Math.max(margin, bounds.width - size.width - margin);
    const top = Math.max(margin, bounds.height - size.height - margin);
    switch (corner) {
        case 'BOTTOM_LEFT': return { x: left, y: bottom };
        case 'TOP_RIGHT': return { x: right, y: top };
        case 'TOP_LEFT': return { x: left, y: top };
        case 'BOTTOM_RIGHT':
        default: return { x: right, y: bottom };
    }
}

function fcChatAssistantClamp01(value) {
    return Math.min(1, Math.max(0, Number(value) || 0));
}

// Keeps an entry in the named storage while timeout() gives a positive number of milliseconds.
// The timeout runs from leaving the page: touch(), called on pagehide, refreshes an entry this page
// saved or restored. Storage may be blocked or full; that must never interrupt the assistant.
window.fcChatAssistantMemory = (storageName, key, timeout, isValid) => {
    const attempt = (action) => {
        try {
            return action(window[storageName]);
        } catch (e) {
            return null;
        }
    };
    // Whether this page saved or restored the entry; only then does leaving the page refresh it
    let held = false;
    const forget = () => {
        held = false;
        attempt(storage => storage.removeItem(key));
    };
    const readValid = () => {
        const entry = attempt(storage => JSON.parse(storage.getItem(key)));
        return entry !== null && typeof entry === 'object'
            && Number.isFinite(entry.at) && entry.at <= Date.now() && isValid(entry) ? entry : null;
    };
    // The entry if it is well formed and within the timeout; anything else is dropped
    const read = () => {
        const entry = readValid();
        if (entry && Date.now() - entry.at <= timeout()) {
            return entry;
        }
        forget();
        return null;
    };
    const write = (entry) => attempt(storage => storage.setItem(key, JSON.stringify(entry)));
    return {
        save(value) {
            if (timeout() > 0) {
                write({ ...value, at: Date.now() });
                held = true;
            }
        },
        // The timeout runs from leaving the page, so a long stay must not expire the entry here
        touch() {
            const entry = timeout() > 0 && held ? readValid() : null;
            if (entry) {
                write({ ...entry, at: Date.now() });
            }
        },
        restore() {
            const entry = timeout() > 0 ? read() : null;
            if (entry) {
                held = true;
            }
            return entry;
        },
        forget,
    };
};

// Remembers where the user dragged the FAB, in the tab's session storage, while the FAB has a
// position-memory timeout in milliseconds.
function fcChatAssistantPositionMemory(root, fab) {
    // FABs on the same origin share the entry unless their hosts have an id
    const memory = window.fcChatAssistantMemory('sessionStorage',
        'fc-chat-assistant-fab-position' + (root.id ? ':' + root.id : ''),
        () => Number.parseFloat(fab.getAttribute('position-memory')) || 0,
        (entry) => Number.isFinite(entry.x) && Number.isFinite(entry.y));
    return {
        save(ratio) {
            memory.save({ x: ratio.x, y: ratio.y });
        },
        touch: memory.touch,
        restore(ratio) {
            const entry = memory.restore();
            if (!entry) {
                return false;
            }
            ratio.x = fcChatAssistantClamp01(entry.x);
            ratio.y = fcChatAssistantClamp01(entry.y);
            return true;
        },
        forget: memory.forget,
    };
}

function fcChatAssistantOnMac() {
    return /mac/i.test(navigator.userAgentData?.platform || navigator.platform || '');
}

// Whether a key press is the assistant's open shortcut: its key, by place or by value, with exactly
// its modifiers. AltGr, which some systems report as Control and Alt, types characters instead, as
// does an input method composing text. A Mac has no AltGr: browsers report Option as one, and it is
// the Alt of the shortcut there.
function fcChatAssistantIsOpenShortcut(root, e) {
    const altGr = e.getModifierState?.('AltGraph') && !fcChatAssistantOnMac();
    if (e.repeat || e.defaultPrevented || e.isComposing || altGr
            || !root.hasAttribute('open-shortcut')) {
        return false;
    }
    let shortcut;
    try {
        shortcut = JSON.parse(root.getAttribute('open-shortcut'));
    } catch (error) {
        return false;
    }
    const pressed = { Control: e.ctrlKey, Alt: e.altKey, Shift: e.shiftKey, Meta: e.metaKey };
    return Array.isArray(shortcut?.keys) && Array.isArray(shortcut.modifiers)
        && (shortcut.keys.includes(e.code) || shortcut.keys.includes(e.key))
        && Object.entries(pressed).every(([name, down]) => down === shortcut.modifiers.includes(name));
}

// Listens for the open shortcut on the whole page while the assistant is in it. Set up by the
// assistant when it attaches, again after each reattach, and torn down when it leaves the page.
window.fcChatAssistantShortcut = (root) => {
    root.__fcShortcutOff?.();
    const handler = (e) => {
        // Inline there is no FAB, and the page shows the conversation once it opens, as it
        // hears from the opened change
        const shown = root.getAttribute('presentation') === 'inline'
            || root.__fcFab?.checkVisibility();
        if (fcChatAssistantIsOpenShortcut(root, e) && !root.hidden && shown) {
            e.preventDefault();
            root.$server?.onClick();
        }
    };
    window.addEventListener('keydown', handler);
    const off = () => {
        window.removeEventListener('keydown', handler);
        if (root.__fcShortcutOff === off) {
            root.__fcShortcutOff = null;
        }
    };
    root.__fcShortcutOff = off;
    (root.__fcCleanups = root.__fcCleanups || []).push(off);
};

// Puts the unread count in front of the page's title while the host asks for it and is visible. Set
// up by the assistant when it attaches, again after each reattach, and stopped when it leaves the
// page.
window.fcChatAssistantTitleCount = (root) => {
    root.__fcTitleCountOff?.();
    const titles = fcChatAssistantTitles();
    titles.add(root);
    const rootObserver = new MutationObserver(titles.update);
    rootObserver.observe(root, { attributes: true, attributeFilter: ['unread', 'unread-in-title', 'hidden'] });
    const off = () => {
        rootObserver.disconnect();
        titles.remove(root);
        if (root.__fcTitleCountOff === off) {
            root.__fcTitleCountOff = null;
        }
    };
    root.__fcTitleCountOff = off;
    (root.__fcCleanups = root.__fcCleanups || []).push(off);
};

// The one keeper of the page's title for every assistant in the document, which shows the sum of
// their counts, so that their counts do not pile up in front of each other.
function fcChatAssistantTitles() {
    if (window.__fcChatAssistantTitles) {
        return window.__fcChatAssistantTitles;
    }
    const roots = new Set();
    // The page's own title and the one written over it, while a count shows
    let base = null;
    let written = null;
    let titleObserver = null;
    const count = () => [...roots].reduce((sum, root) => sum
        + (root.hasAttribute('unread-in-title') && !root.hidden
            ? Number.parseInt(root.getAttribute('unread'), 10) || 0 : 0), 0);
    const update = () => {
        const title = document.title;
        // A title other than the one written is the page's own
        if (title !== written) {
            base = title;
        }
        const unread = count();
        if (unread > 0) {
            const next = base ? `(${unread}) ${base}` : `(${unread})`;
            if (title !== next) {
                document.title = next;
            }
            // Read back, as the browser trims and collapses the spaces of a title
            written = document.title;
            if (!titleObserver) {
                // Setting the title replaces the text of the title element, or adds the element
                titleObserver = new MutationObserver(update);
                titleObserver.observe(document.head, { childList: true, subtree: true, characterData: true });
            }
        } else {
            if (written !== null && title === written) {
                document.title = base;
            }
            base = null;
            written = null;
            titleObserver?.disconnect();
            titleObserver = null;
        }
    };
    window.__fcChatAssistantTitles = {
        add(root) {
            roots.add(root);
            update();
        },
        remove(root) {
            roots.delete(root);
            update();
        },
        update,
    };
    return window.__fcChatAssistantTitles;
}

window.fcChatAssistantMovement = (root, item, fab, marginRaw, sensitivityRaw, positionRaw) => {
    // Prevent duplicate initialization
    const guard = `__fcChatAssistantMovement`;
    if (item[guard]) {
        return;
    }
    item[guard] = true;
    // The wrapper stays the same element when the host is moved, so its listeners go with the rest
    const listening = new AbortController();
    const margin = parseFloat(marginRaw);
    const sensitivity = parseFloat(sensitivityRaw);
    const sizeTransition = 'transform 0.2s ease';
    const snapTransition = 'all 0.5s cubic-bezier(0.175, 0.885, 0.32, 1.275)';
    const position = { x: margin, y: margin };
    const initialPosition = { x: margin, y: margin };
    // Ratios run from 0 at the right/bottom edge to 1 at the left/top one, so a resize keeps the
    // FAB's place
    const ratio = { x: 0, y: 0 };
    const memory = fcChatAssistantPositionMemory(root, fab);

    let screenWidth = window.innerWidth;
    let screenHeight = window.innerHeight;
    let isDragging = false;

    item.style.transition = sizeTransition;

    const resizeHandler = (_) => {
        screenWidth = window.innerWidth;
        screenHeight = window.innerHeight;

        // The popover content part clamps itself to the viewport (max-height/width: 100%), so no
        // manual container shrinking is needed here. Just keep the FAB within the new screen bounds.
        // Only an anchored FAB is placed against the viewport; one in a container keeps its offsets.
        if (fab.hasAttribute('anchored')) {
            applyRatio();
        } else {
            snapToBoundary();
        }
        fcChatAssistantPlaceFabMessage(item);
    };
    window.addEventListener("resize", resizeHandler);
    const pageHideHandler = () => memory.touch();
    window.addEventListener("pagehide", pageHideHandler);
    // The shortcut acts while the FAB shows
    root.__fcFab = fab;

    // Hiding the host would not hide a wrapper lifted into <body>, so it goes back home meanwhile
    item.__fcRoot = root;
    const visibilityObserver = new MutationObserver(
        () => window.fcChatAssistantPortalFab(item, fab.hasAttribute('anchored')));
    visibilityObserver.observe(root, { attributes: true, attributeFilter: ['hidden'] });

    (root.__fcCleanups = root.__fcCleanups || []).push(() => {
        window.removeEventListener("resize", resizeHandler);
        root.__fcFab = null;
        window.removeEventListener("pagehide", pageHideHandler);
        visibilityObserver.disconnect();
        window.fcChatAssistantMobileModeOff?.(root);
        window.fcChatAssistantScreenSizeOffAll?.(root);
        // Put the wrapper back in its home slot so it is removed with the detached host, not left
        // behind in <body>; on reattach this function re-runs and re-portals it.
        fcChatAssistantRestoreFab(item);
        // Clear the init guards so movement re-initializes on reattach.
        listening.abort();
        item[guard] = false;
        root['fc-chat-assistant-drag-listener'] = null;
    });

    // Escape any ancestor containing block by portaling the wrapper to <body> while anchored,
    // outside a shadow root.
    window.fcChatAssistantPortalFab(item, fab.hasAttribute('anchored'));

    // Update FAB position
    function updatePosition() {
        item.style.right = position.x + 'px';
        item.style.bottom = position.y + 'px';
    }

    function room() {
        const size = fcChatAssistantSize(fab);
        return {
            x: Math.max(0, screenWidth - size.width - 2 * margin),
            y: Math.max(0, screenHeight - size.height - 2 * margin),
        };
    }

    function syncRatio() {
        const available = room();
        ratio.x = available.x > 0 ? fcChatAssistantClamp01((position.x - margin) / available.x) : 0;
        ratio.y = available.y > 0 ? fcChatAssistantClamp01((position.y - margin) / available.y) : 0;
    }

    function applyRatio() {
        const available = room();
        position.x = margin + ratio.x * available.x;
        position.y = margin + ratio.y * available.y;
        updatePosition();
    }

    item.__fcMovement = {
        moveTo(x, y) {
            position.x = x;
            position.y = y;
            syncRatio();
            memory.forget();
        },
    };

    // Ensure the item stays within the screen and margin bounds
    function snapToBoundary() {
        // Get current dimensions to account for transforms
        const itemRect = fab.getBoundingClientRect();
        
        const xMax = Math.max(margin, screenWidth - itemRect.width - margin);
        const yMax = Math.max(margin, screenHeight - itemRect.height - margin);
        const x = position.x;
        const y = position.y;
        if (x < margin) position.x = margin;
        if (x > xMax) position.x = xMax;
        if (y < margin) position.y = margin;
        if (y > yMax) position.y = yMax;
        updatePosition();
    }

    // Determine if the pointer event should be treated as a click (no significant movement, based on sensitivity threshold)
    function isClickOnlyEvent() {
        const dx = Math.abs(position.x - initialPosition.x);
        const dy = Math.abs(position.y - initialPosition.y);
        return dx < sensitivity && dy < sensitivity;
    }

    item.addEventListener('pointerdown', (e) => {
        if (fcChatAssistantFromFabMessage(e)) return;
        isDragging = fab.hasAttribute('movable') && fab.hasAttribute('anchored');
        if (!isDragging) return;
        fab.classList.add('dragging');
        item.setPointerCapture(e.pointerId);
        item.style.transition = sizeTransition;
        initialPosition.x = position.x;
        initialPosition.y = position.y;
    }, { signal: listening.signal });

    item.addEventListener('pointermove', (e) => {
        if (!isDragging) return;
        const itemRect = fab.getBoundingClientRect();
        // Candidate position from the right/bottom edges, keeping the FAB centered on the cursor.
        const nextX = screenWidth - e.clientX - (itemRect.width / 2);
        const nextY = screenHeight - e.clientY - (itemRect.height / 2);
        // Ignore movement below the sensitivity threshold, and do not mutate position for it, so a
        // click never nudges the FAB when it is later committed by snapToBoundary/updatePosition.
        if (Math.abs(nextX - initialPosition.x) < sensitivity
            && Math.abs(nextY - initialPosition.y) < sensitivity) {
            return;
        }
        position.x = nextX;
        position.y = nextY;
        updatePosition();
    }, { signal: listening.signal });

    item.addEventListener('click', (e) => {
        if (!fcChatAssistantFromFabMessage(e)) onFabClick(e);
    }, { signal: listening.signal });
    // The FAB settles after a drag or a resize with a transition; the message follows its final place
    item.addEventListener('transitionend', () => fcChatAssistantPlaceFabMessage(item),
        { signal: listening.signal });
    item.addEventListener('pointerup', (e) => stopDragging(e), { signal: listening.signal });
    item.addEventListener('pointerleave', (e) => stopDragging(e), { signal: listening.signal });
    item.addEventListener('pointercancel', (e) => stopDragging(e), { signal: listening.signal });

    function stopDragging(e) {
        if(isDragging) {
            isDragging = false;
            item.style.transition = snapTransition + ', ' + sizeTransition;
            fab.classList.remove('dragging');
            if (item.hasPointerCapture(e.pointerId)) {
                item.releasePointerCapture(e.pointerId);
            }
            snapToBoundary();
            if (isClickOnlyEvent()) {
                root.$server?.onClick();
            } else {
                syncRatio();
                memory.save(ratio);
            }
        }
    }

    // A movable FAB opens on the release of a pointer that did not drag it, so its click is ignored;
    // a click from the keyboard or an assistive technology, which comes with no pointer, is not
    function onFabClick(e) {
        if(!fab.hasAttribute('movable') || !fab.hasAttribute('anchored') || e.detail === 0) {
            root.$server?.onClick();
        }
    }

    // Apply the configured corner once the FAB has a real size. getBoundingClientRect returns 0
    // before the first layout pass (and while the FAB lives in a hidden tab), which would push it
    // off-screen for any corner other than the bottom-right default. An IntersectionObserver fires
    // when the FAB becomes visible, so the size is known by then.
    function applyCorner() {
        const start = fcChatAssistantCornerPosition(item, fab, positionRaw, margin);
        position.x = start.x;
        position.y = start.y;
        syncRatio();
        if (fab.hasAttribute('movable') && fab.hasAttribute('anchored') && memory.restore(ratio)) {
            applyRatio();
        }
        initialPosition.x = position.x;
        initialPosition.y = position.y;
        updatePosition();
    }
    if (fcChatAssistantSize(fab).width > 0) {
        applyCorner();
    } else {
        const observer = new IntersectionObserver((_, obs) => {
            if (fcChatAssistantSize(fab).width > 0) {
                obs.disconnect();
                applyCorner();
            }
        });
        observer.observe(fab);
        // The callback only disconnects once the FAB has a real size, so a host that detaches while
        // the FAB is still 0x0 (e.g. in a tab that is never shown) would leave the observer holding
        // a reference to it. Tear it down with the rest of the module's cleanups.
        root.__fcCleanups.push(() => observer.disconnect());
    }

    updatePosition();
};

// Whether a pointer event comes from the message or the menu next to the FAB, which sit in the
// FAB's wrapper but must neither drag nor toggle it.
function fcChatAssistantFromFabMessage(e) {
    return e.composedPath().some(el => el.classList?.contains('fc-chat-assistant-fab-message')
        || el.classList?.contains('fc-chat-assistant-fab-menu'));
}

// Puts the message and the menu next to the FAB on the side with more room: above or below it, and
// aligned with its edge nearest the middle of the viewport. What would still leave the screen is
// moved back into it, and the menu scrolls when it is taller than the room it has.
function fcChatAssistantPlaceFabMessage(item) {
    const rect = item.getBoundingClientRect();
    const margin = 8;
    item.querySelectorAll('.fc-chat-assistant-fab-message, .fc-chat-assistant-fab-menu').forEach(next => {
        if (next.hidden) {
            return;
        }
        const below = rect.top < window.innerHeight - rect.bottom;
        next.toggleAttribute('below', below);
        next.toggleAttribute('start', rect.left + rect.width / 2 < window.innerWidth / 2);
        // The menu's padding holds the shadows of its actions: it takes room, and it may go off
        // screen where only what it holds must not
        const inset = next.classList.contains('fc-chat-assistant-fab-menu')
            ? Number.parseFloat(getComputedStyle(next).paddingLeft) || 0 : 0;
        next.style.maxHeight = Math.max(0, (below ? window.innerHeight - rect.bottom : rect.top)
            - 12 - margin + 2 * inset) + 'px';
        next.style.translate = '';
        const placed = next.getBoundingClientRect();
        const left = placed.left + inset;
        const right = placed.right - inset;
        const shift = left < margin ? margin - left
            : right > window.innerWidth - margin ? window.innerWidth - margin - right : 0;
        if (shift) {
            next.style.translate = shift + 'px 0';
        }
    });
}

// The focus was on the menu that just closed: it goes back to the FAB, unless it moved on. The menu
// may sit in a shadow root, whose focused element the document only knows as the root's host
window.fcChatAssistantFabMenuClosed = (item, menu) => {
    const active = menu.getRootNode().activeElement ?? document.activeElement;
    if (menu.__fcFabMenuFocused || !active || active === document.body || menu.contains(active)) {
        item.querySelector('.fc-chat-assistant-fab')?.focus({ preventScroll: true });
    }
    menu.__fcFabMenuFocused = false;
};

// Shows the menu of actions next to the FAB with the focus on its first action. The arrow keys move
// through the actions; Escape, or a click outside the FAB and its menu, dismisses it.
window.fcChatAssistantFabMenu = (root, item, menu) => {
    fcChatAssistantPlaceFabMessage(item);
    if (!menu.__fcFabMenu) {
        const listening = new AbortController();
        const options = { signal: listening.signal };
        menu.__fcFabMenu = listening;
        const items = () => [...menu.querySelectorAll('[role=menuitem]')];
        // Whether the focus is in the menu, which hiding it may already have moved elsewhere
        menu.addEventListener('focusin', () => { menu.__fcFabMenuFocused = true; }, options);
        menu.addEventListener('focusout', e => {
            if (!menu.contains(e.relatedTarget)) menu.__fcFabMenuFocused = false;
        }, options);
        menu.addEventListener('keydown', e => {
            const all = items();
            const at = all.indexOf(e.composedPath().find(el => all.includes(el)));
            const next = { ArrowDown: at + 1, ArrowUp: at - 1, Home: 0, End: all.length - 1 }[e.key];
            if (next !== undefined && all.length) {
                e.preventDefault();
                all[(next + all.length) % all.length].focus();
            } else if (e.key === 'Escape') {
                e.preventDefault();
                root.$server?.onFabMenuDismissed();
            } else if (e.key === 'Tab') {
                // Leaving the menu with the keyboard closes it, as a click elsewhere does, and the
                // focus goes on to where the key takes it
                menu.__fcFabMenuFocused = false;
                root.$server?.onFabMenuDismissed();
            }
        }, options);
        const outside = e => {
            if (!menu.hidden && !e.composedPath().includes(item)) {
                root.$server?.onFabMenuDismissed();
            }
        };
        document.addEventListener('pointerdown', outside, { capture: true, signal: listening.signal });
        (root.__fcCleanups = root.__fcCleanups || []).push(() => {
            listening.abort();
            menu.__fcFabMenu = null;
        });
    }
    menu.scrollTop = 0;
    requestAnimationFrame(() => menu.querySelector('[role=menuitem]')?.focus({ preventScroll: true }));
};

// While the FAB offers actions, it opens their menu, so it tells assistive technology that instead of
// the chat window: the popover writes its own state on the FAB whenever the window opens or closes,
// and this writes the menu's back. Without actions, the popover's state is put back
window.fcChatAssistantFabAria = (root, fab, menu, popover) => {
    if (fab.__fcFabAria) {
        return;
    }
    const set = (name, value) => {
        if (value === null) {
            fab.removeAttribute(name);
        } else if (fab.getAttribute(name) !== value) {
            fab.setAttribute(name, value);
        }
    };
    let overridden = false;
    const sync = () => {
        if (fab.hasAttribute('data-fab-menu')) {
            const opened = !menu.hidden;
            overridden = true;
            set('aria-haspopup', 'menu');
            set('aria-expanded', String(opened));
            set('aria-controls', opened && menu.id ? menu.id : null);
        } else if (overridden) {
            overridden = false;
            set('aria-haspopup', 'dialog');
            set('aria-expanded', String(!!popover.opened));
            set('aria-controls', null);
        }
    };
    const observers = [new MutationObserver(sync), new MutationObserver(sync)];
    observers[0].observe(fab, { attributes: true,
        attributeFilter: ['aria-haspopup', 'aria-expanded', 'aria-controls', 'data-fab-menu'] });
    observers[1].observe(menu, { attributes: true, attributeFilter: ['hidden'] });
    fab.__fcFabAria = observers;
    (root.__fcCleanups = root.__fcCleanups || []).push(() => {
        observers.forEach(observer => observer.disconnect());
        fab.__fcFabAria = null;
        root['fc-chat-assistant-fab-aria'] = null;
    });
    sync();
};

// Shows the message next to the FAB and runs out its time, which stops while the pointer or the
// keyboard focus is on it. The server ignores a timeout or a click whose generation is no longer
// the current one, so a message that replaced another is neither hidden nor activated by the first.
window.fcChatAssistantFabMessage = (root, item, message, durationRaw, generation) => {
    if (!message.__fcFabMessage) {
        message.__fcFabMessage = fcChatAssistantFabMessageTimer(root, message);
    }
    message.__fcFabMessage.start(Number(durationRaw), generation);
    fcChatAssistantPlaceFabMessage(item);
};

function fcChatAssistantFabMessageTimer(root, message) {
    let timer = null;
    let remaining = 0;
    let startedAt = 0;
    let generation = 0;
    let holds = 0;
    const stop = () => {
        if (timer) {
            clearTimeout(timer);
            timer = null;
            remaining -= Date.now() - startedAt;
        }
    };
    const run = () => {
        if (!timer && holds === 0 && remaining > 0) {
            startedAt = Date.now();
            timer = setTimeout(() => {
                timer = null;
                remaining = 0;
                root.$server?.onFabMessageTimeout(generation);
            }, remaining);
        }
    };
    const hold = () => {
        holds++;
        stop();
    };
    const release = () => {
        holds = Math.max(0, holds - 1);
        run();
    };
    // The server ignores the click of a message that has since been replaced
    message.querySelector('.fc-chat-assistant-fab-message-body')
        ?.addEventListener('click', () => root.$server?.onFabMessageActivated(generation));
    message.addEventListener('pointerenter', hold);
    message.addEventListener('pointerleave', release);
    message.addEventListener('focusin', hold);
    message.addEventListener('focusout', release);
    return {
        start(duration, current) {
            stop();
            generation = current;
            remaining = duration;
            (root.__fcCleanups = root.__fcCleanups || []).push(stop);
            run();
        },
    };
}

// Moves the FAB back to the given corner, animating the transition like a drag-snap.
window.fcChatAssistantResetPosition = (item, marginRaw, positionRaw) => {
    const margin = parseFloat(marginRaw);
    const fab = item.querySelector('.fc-chat-assistant-fab') || item;
    const target = fcChatAssistantCornerPosition(item, fab, positionRaw, margin);
    // A gentle ease-out with a small overshoot (1.1 vs the snappier 1.275 used while dragging) so the
    // reset settles into the corner without bouncing.
    const resetTransition = 'all 0.45s cubic-bezier(0.22, 0.61, 0.36, 1.1)';
    item.style.transition = resetTransition;
    item.style.right = target.x + 'px';
    item.style.bottom = target.y + 'px';
    // Keep the live drag state in sync so the next drag starts from the reset position. Before the
    // movement is initialized the saved position is kept on purpose: a corner configured while the
    // view is built must not discard it on every page load.
    item.__fcMovement?.moveTo(target.x, target.y);
};

// Removes any active media-query listener, freezing the component in its current mode. Also clears
// the server-side listener guard so a later re-enable re-attaches cleanly.
window.fcChatAssistantMobileModeOff = (root) => {
    if (root.__fcMobileMql && root.__fcMobileHandler) {
        root.__fcMobileMql.removeEventListener('change', root.__fcMobileHandler);
    }
    root.__fcMobileMql = null;
    root.__fcMobileHandler = null;
    root['fc-chat-assistant-mobile-listener'] = null;
};

// Watches the viewport width against the given breakpoint and notifies the server whenever the
// mobile/desktop state changes. Fires once immediately so the initial mode matches the viewport.
// A breakpoint of 0 (or less) disables mobile mode entirely (always desktop).
window.fcChatAssistantMobileMode = (root, breakpointRaw) => {
    // Replace any previous listener so repeated calls (e.g. breakpoint changes) don't stack up.
    window.fcChatAssistantMobileModeOff(root);
    const breakpoint = parseFloat(breakpointRaw);
    if (!(breakpoint > 0)) {
        // Disabled: ensure desktop mode and register no listener.
        root.$server?.onMobileModeChange(false);
        return;
    }
    const mql = window.matchMedia('(max-width: ' + breakpoint + 'px)');
    const handler = (e) => root.$server?.onMobileModeChange(e.matches);
    mql.addEventListener('change', handler);
    root.__fcMobileMql = mql;
    root.__fcMobileHandler = handler;
    // Evaluate the current viewport so the initial mode is correct.
    handler(mql);
};

// Watches the CHAT WINDOW's own size (the given overlay Div, which fills the popover content) against a
// width and/or height threshold, identified by `key`. A null threshold means that axis is not tracked;
// when both are given they must both be satisfied (AND). The server is notified only when the
// above/below state actually flips (crossing), plus once on registration with the initial state, so a
// resize within one side of the threshold sends no calls. Multiple keys coexist independently.
window.fcChatAssistantScreenSize = (root, overlayDiv, key, widthRaw, heightRaw) => {
    if (!root.__fcScreenSizeListeners) {
        root.__fcScreenSizeListeners = {};
    }
    // Replace any previous registration under this key so repeated calls don't stack observers.
    window.fcChatAssistantScreenSizeOff(root, key);

    const width = parseFloat(widthRaw);
    const height = parseFloat(heightRaw);
    const isAbove = (rect) =>
        (Number.isNaN(width) || rect.width >= width)
        && (Number.isNaN(height) || rect.height >= height);

    const entry = { observer: null, last: null };
    const notify = (rect) => {
        // Ignore the pre-layout 0x0 state so the initial delivery reflects the real size.
        if (rect.width === 0 && rect.height === 0) {
            return;
        }
        const above = isAbove(rect);
        if (above !== entry.last) {
            entry.last = above;
            root.$server?.onScreenSizeChange(key, above);
        }
    };

    // Both deliveries measure the same box: the observer's own contentRect excludes the padding that
    // `container` carries in desktop mode, so mixing it with getBoundingClientRect() below would let
    // a threshold near the current size report one state on registration and the opposite one on the
    // first observer callback.
    entry.observer = new ResizeObserver(() => notify(overlayDiv.getBoundingClientRect()));
    entry.observer.observe(overlayDiv);
    root.__fcScreenSizeListeners[key] = entry;
    // Deliver the current state immediately (if already laid out; otherwise the observer's first
    // callback delivers it).
    notify(overlayDiv.getBoundingClientRect());
};

// Removes the size observer registered under `key` (no-op if absent).
window.fcChatAssistantScreenSizeOff = (root, key) => {
    const listeners = root.__fcScreenSizeListeners;
    if (listeners && listeners[key]) {
        listeners[key].observer?.disconnect();
        delete listeners[key];
    }
    // Clear the refresh guard so the same key can be re-registered later.
    root['fc-chat-assistant-screen-size-' + key] = null;
};

// Removes every screen-size observer (used on disconnect).
window.fcChatAssistantScreenSizeOffAll = (root) => {
    const listeners = root.__fcScreenSizeListeners;
    if (listeners) {
        Object.keys(listeners).forEach((key) => {
            listeners[key].observer?.disconnect();
            // Clear the per-key refresh guard too (mirroring fcChatAssistantScreenSizeOff), otherwise it
            // would block re-registration of the same key after a detach/reattach.
            root['fc-chat-assistant-screen-size-' + key] = null;
        });
    }
    root.__fcScreenSizeListeners = {};
};

// Remembers where the message list is scrolled to while it is shown
window.fcChatAssistantTrackScroll = (list) => {
    if (list.__fcScrollTracked) {
        return;
    }
    list.__fcScrollTracked = true;
    list.addEventListener('scroll', () => {
        if (list.isConnected && list.clientHeight > 0) {
            list.__fcScrollTop = list.scrollTop;
        }
    }, { passive: true });
};

// Scrolls the message list back to where it was once it is shown in the surface it moved to, which
// may take a few frames to open, and has the list render the messages there
window.fcChatAssistantRestoreScroll = (list, attempts = 0) => {
    requestAnimationFrame(() => {
        if (list.clientHeight === 0 && attempts < 30) {
            window.fcChatAssistantRestoreScroll(list, attempts + 1);
            return;
        }
        if (list.__fcScrollTop !== undefined) {
            list.scrollTop = list.__fcScrollTop;
        }
        list.requestContentUpdate?.();
    });
};
