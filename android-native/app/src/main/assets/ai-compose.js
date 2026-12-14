((origin, prompt, file) => {
    // Check the current document too, since WebView navigation is asynchronous.
    if (location.origin !== origin) return 'wrong-origin';
    const selectors = [
        '#prompt-textarea', 'rich-textarea [contenteditable="true"]',
        '.ProseMirror[contenteditable="true"]', '[data-lexical-editor="true"]',
        'main [role="textbox"][contenteditable="true"]', 'main textarea',
        'div[contenteditable="true"]', 'textarea'
    ];
    const visible = field => {
        const rect = field.getBoundingClientRect();
        const hint = [field.type, field.placeholder, field.getAttribute('aria-label')].join(' ');
        return rect.width && rect.height && !field.disabled && !field.readOnly &&
            (field.isContentEditable || field.tagName === 'TEXTAREA') &&
            !field.closest('[role="search"], [aria-hidden="true"]') &&
            !/\b(search|buscar|captcha)\b/i.test(hint) &&
            getComputedStyle(field).visibility !== 'hidden';
    };
    let editor;
    for (const selector of selectors) {
        const fields = Array.from(document.querySelectorAll(selector)).filter(visible);
        if (fields.length) {
            editor = fields[fields.length - 1];
            break;
        }
    }
    if (!editor) return 'waiting';
    if (file) {
        const raw = atob(file.data);
        const bytes = new Uint8Array(raw.length);
        for (let i = 0; i < raw.length; i++) bytes[i] = raw.charCodeAt(i);
        const transfer = new DataTransfer();
        transfer.items.add(new File([bytes], file.name, {type:file.type}));
        const picker = Array.from(document.querySelectorAll('input[type=file]')).find(input =>
            !input.disabled && (!input.accept || input.accept.split(',').some(kind =>
                ['*/*', file.type, file.type.split('/')[0]+'/*', '.png'].includes(kind.trim()))));
        if (picker) {
            picker.files = transfer.files;
            picker.dispatchEvent(new Event('change', {bubbles:true}));
            return 'attached';
        }
        editor.focus();
        const event = new ClipboardEvent('paste', {bubbles:true,cancelable:true,clipboardData:transfer});
        return editor.dispatchEvent(event) ? 'manual' : 'attached';
    }
    const plain = editor.tagName === 'TEXTAREA';
    const text = () => (plain ? editor.value : editor.innerText || editor.textContent || '').trim();
    const normalize = s => s.replace(/\s+/g,' ').trim();
    if (normalize(text()) === normalize(prompt)) return 'ready';
    if (text()) return 'draft';
    editor.focus();
    if (plain) {
        const setter = Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype,'value').set;
        setter.call(editor, prompt);
        editor.dispatchEvent(new InputEvent('input',{bubbles:true,inputType:'insertText',data:prompt}));
    } else {
        const range = document.createRange();
        range.selectNodeContents(editor);
        const selection = window.getSelection();
        selection.removeAllRanges();
        selection.addRange(range);
        if (!document.execCommand('insertText',false,prompt) && !text()) {
            editor.textContent = prompt;
            editor.dispatchEvent(new InputEvent('input',{bubbles:true,inputType:'insertText',data:prompt}));
        }
    }
    return normalize(text()) === normalize(prompt) ? 'ready' : 'waiting';
})
