(() => {
  const chatCopy = {
    hi: {
      'Ask SinchAI': '\u0938\u093f\u0902\u091aAI \u0938\u0947 \u092a\u0942\u091b\u0947\u0902', 'Your question': '\u0906\u092a\u0915\u093e \u092a\u094d\u0930\u0936\u094d\u0928',
      'Type your question': '\u0905\u092a\u0928\u093e \u092a\u094d\u0930\u0936\u094d\u0928 \u0932\u093f\u0916\u0947\u0902', Send: '\u092d\u0947\u091c\u0947\u0902', 'Close chat': '\u091a\u0948\u091f \u092c\u0902\u0926 \u0915\u0930\u0947\u0902', Back: '\u0935\u093e\u092a\u0938',
      'Choose a topic, then select a question. Answers use saved database records.': '\u0935\u093f\u0937\u092f \u091a\u0941\u0928\u0947\u0902, \u092b\u093f\u0930 \u092a\u094d\u0930\u0936\u094d\u0928 \u091a\u0941\u0928\u0947\u0902\u0964 \u0909\u0924\u094d\u0924\u0930 \u0938\u0939\u0947\u091c\u0947 \u0921\u0947\u091f\u093e\u092c\u0947\u0938 \u0930\u093f\u0915\u0949\u0930\u094d\u0921 \u092a\u0930 \u0906\u0927\u093e\u0930\u093f\u0924 \u0939\u0948\u0902\u0964',
      'I can help you sign in. Ask about your username, password, or access.': '\u092e\u0948\u0902 \u0938\u093e\u0907\u0928 \u0907\u0928 \u092e\u0947\u0902 \u092e\u0926\u0926 \u0915\u0930 \u0938\u0915\u0924\u093e \u0939\u0942\u0901\u0964 \u0909\u092a\u092f\u094b\u0917\u0915\u0930\u094d\u0924\u093e \u0928\u093e\u092e, \u092a\u093e\u0938\u0935\u0930\u094d\u0921 \u092f\u093e \u0905\u0915\u094d\u0938\u0947\u0938 \u0915\u0947 \u092c\u093e\u0930\u0947 \u092e\u0947\u0902 \u092a\u0942\u091b\u0947\u0902\u0964',
      'Ask about the latest reservoir reading or where to find a feature.': '\u0928\u0935\u0940\u0928\u0924\u092e \u091c\u0932\u093e\u0936\u092f \u092a\u093e\u0920 \u092f\u093e \u0915\u093f\u0938\u0940 \u0938\u0941\u0935\u093f\u0927\u093e \u0915\u0947 \u0938\u094d\u0925\u093e\u0928 \u0915\u0947 \u092c\u093e\u0930\u0947 \u092e\u0947\u0902 \u092a\u0942\u091b\u0947\u0902\u0964',
      'Dam information': '\u092c\u093e\u0901\u0927 \u0915\u0940 \u091c\u093e\u0928\u0915\u093e\u0930\u0940', 'WUA information': 'WUA \u0915\u0940 \u091c\u093e\u0928\u0915\u093e\u0930\u0940', 'WRD and system information': 'WRD \u0914\u0930 \u0938\u093f\u0938\u094d\u091f\u092e \u0915\u0940 \u091c\u093e\u0928\u0915\u093e\u0930\u0940',
      'Current live storage': '\u0935\u0930\u094d\u0924\u092e\u093e\u0928 \u0909\u092a\u092f\u094b\u0917\u0940 \u092d\u0902\u0921\u093e\u0930', 'Previous-year live storage': '\u092a\u093f\u091b\u0932\u0947 \u0935\u0930\u094d\u0937 \u0915\u093e \u0909\u092a\u092f\u094b\u0917\u0940 \u092d\u0902\u0921\u093e\u0930', 'Gross storage': '\u0915\u0941\u0932 \u092d\u0902\u0921\u093e\u0930', 'Reservoir level and live percentage': '\u091c\u0932\u093e\u0936\u092f \u0915\u093e \u0938\u094d\u0924\u0930 \u0914\u0930 \u0909\u092a\u092f\u094b\u0917\u0940 \u092d\u0902\u0921\u093e\u0930 \u092a\u094d\u0930\u0924\u093f\u0936\u0924',
      'Select a WUA:': 'WUA \u091a\u0941\u0928\u0947\u0902:', 'Selected WUA:': '\u091a\u092f\u0928\u093f\u0924 WUA:', 'Choose a value:': '\u092e\u093e\u0928 \u091a\u0941\u0928\u0947\u0902:',
      Entitlement: '\u092a\u093e\u0928\u0940 \u0906\u0935\u0902\u091f\u0928', 'Water requested': '\u092e\u093e\u0902\u0917\u093e \u0917\u092f\u093e \u092a\u093e\u0928\u0940', 'Approved water': '\u0938\u094d\u0935\u0940\u0915\u0943\u0924 \u092a\u093e\u0928\u0940', 'Released so far': '\u0905\u092c \u0924\u0915 \u091c\u093e\u0930\u0940 \u092a\u093e\u0928\u0940', 'Remaining approved water': '\u092c\u0915\u093e\u092f\u093e \u0938\u094d\u0935\u0940\u0915\u0943\u0924 \u092a\u093e\u0928\u0940',
      'Number of WUA accounts': 'WUA \u0916\u093e\u0924\u094b\u0902 \u0915\u0940 \u0938\u0902\u0916\u094d\u092f\u093e', 'Number of WRD accounts': 'WRD \u0916\u093e\u0924\u094b\u0902 \u0915\u0940 \u0938\u0902\u0916\u094d\u092f\u093e', 'Number of WUAs': 'WUA \u0915\u0940 \u0938\u0902\u0916\u094d\u092f\u093e', 'Release cycles and amounts': '\u091c\u0932 \u0935\u093f\u0924\u0930\u0923 \u091a\u0915\u094d\u0930 \u0914\u0930 \u092e\u093e\u0924\u094d\u0930\u093e\u090f\u0901',
      'Looking it up...': '\u0916\u094b\u091c\u093e \u091c\u093e \u0930\u0939\u093e \u0939\u0948...', 'The assistant could not connect. If your session expired, sign in again.': '\u0938\u0939\u093e\u092f\u0915 \u0938\u0947 \u091c\u0941\u0921\u093c\u093e \u0928\u0939\u0940\u0902 \u091c\u093e \u0938\u0915\u093e\u0964 \u0938\u0924\u094d\u0930 \u0938\u092e\u093e\u092a\u094d\u0924 \u0939\u094b \u0917\u092f\u093e \u0939\u094b \u0924\u094b \u092b\u093f\u0930 \u0938\u093e\u0907\u0928 \u0907\u0928 \u0915\u0930\u0947\u0902\u0964'
    },
    mr: {
      'Ask SinchAI': 'SinchAI \u0932\u093e \u0935\u093f\u091a\u093e\u0930\u093e', 'Your question': '\u0924\u0941\u092e\u091a\u093e \u092a\u094d\u0930\u0936\u094d\u0928',
      'Type your question': '\u0924\u0941\u092e\u091a\u093e \u092a\u094d\u0930\u0936\u094d\u0928 \u0932\u093f\u0939\u093e', Send: '\u092a\u093e\u0920\u0935\u093e', 'Close chat': '\u091a\u0945\u091f \u092c\u0902\u0926 \u0915\u0930\u093e', Back: '\u092e\u093e\u0917\u0947',
      'Choose a topic, then select a question. Answers use saved database records.': '\u0935\u093f\u0937\u092f \u0928\u093f\u0935\u0921\u093e, \u0928\u0902\u0924\u0930 \u092a\u094d\u0930\u0936\u094d\u0928 \u0928\u093f\u0935\u0921\u093e. \u0909\u0924\u094d\u0924\u0930\u0947 \u0938\u093e\u0920\u0935\u0932\u0947\u0932\u094d\u092f\u093e \u0921\u0947\u091f\u093e\u092c\u0947\u0938 \u0928\u094b\u0902\u0926\u0940\u0902\u0935\u0930 \u0906\u0927\u093e\u0930\u093f\u0924 \u0906\u0939\u0947\u0924.',
      'I can help you sign in. Ask about your username, password, or access.': '\u092e\u0940 \u0938\u093e\u0907\u0928 \u0907\u0928 \u0915\u0930\u0923\u094d\u092f\u093e\u0938 \u092e\u0926\u0924 \u0915\u0930\u0942 \u0936\u0915\u0924\u094b. \u0924\u0941\u092e\u091a\u0947 \u0928\u093e\u0935, \u092a\u093e\u0938\u0935\u0930\u094d\u0921 \u0915\u093f\u0902\u0935\u093e \u092a\u094d\u0930\u0935\u0947\u0936\u093e\u092c\u0926\u094d\u0926\u0932 \u0935\u093f\u091a\u093e\u0930\u093e.',
      'Ask about the latest reservoir reading or where to find a feature.': '\u0924\u093e\u091c\u094d\u092f\u093e \u091c\u0932\u093e\u0936\u092f \u0928\u094b\u0902\u0926\u0940\u092c\u0926\u094d\u0926\u0932 \u0915\u093f\u0902\u0935\u093e \u0915\u094b\u0923\u0924\u0947 \u0935\u0948\u0936\u093f\u0937\u094d\u091f\u094d\u092f \u0915\u0941\u0920\u0947 \u0906\u0939\u0947 \u092f\u093e\u092c\u0926\u094d\u0926\u0932 \u0935\u093f\u091a\u093e\u0930\u093e.',
      'Dam information': '\u0927\u0930\u0923\u093e\u091a\u0940 \u092e\u093e\u0939\u093f\u0924\u0940', 'WUA information': 'WUA \u092e\u093e\u0939\u093f\u0924\u0940', 'WRD and system information': 'WRD \u0906\u0923\u093f \u092a\u094d\u0930\u0923\u093e\u0932\u0940\u091a\u0940 \u092e\u093e\u0939\u093f\u0924\u0940',
      'Current live storage': '\u0938\u0927\u094d\u092f\u093e\u091a\u093e \u0909\u092a\u092f\u0941\u0915\u094d\u0924 \u0938\u093e\u0920\u093e', 'Previous-year live storage': '\u092e\u093e\u0917\u0940\u0932 \u0935\u0930\u094d\u0937\u093e\u091a\u093e \u0909\u092a\u092f\u0941\u0915\u094d\u0924 \u0938\u093e\u0920\u093e', 'Gross storage': '\u090f\u0915\u0942\u0923 \u0938\u093e\u0920\u093e', 'Reservoir level and live percentage': '\u091c\u0932\u093e\u0936\u092f\u093e\u091a\u0940 \u092a\u093e\u0924\u0933\u0940 \u0906\u0923\u093f \u0909\u092a\u092f\u0941\u0915\u094d\u0924 \u0938\u093e\u0920\u094d\u092f\u093e\u091a\u0940 \u091f\u0915\u094d\u0915\u0947\u0935\u093e\u0930\u0940',
      'Select a WUA:': 'WUA \u0928\u093f\u0935\u0921\u093e:', 'Selected WUA:': '\u0928\u093f\u0935\u0921\u0932\u0947\u0932\u0947 WUA:', 'Choose a value:': '\u092e\u093e\u0939\u093f\u0924\u0940 \u0928\u093f\u0935\u0921\u093e:',
      Entitlement: '\u092a\u093e\u0923\u094d\u092f\u093e\u091a\u093e \u0939\u093f\u0938\u094d\u0938\u093e', 'Water requested': '\u092e\u093e\u0917\u093f\u0924\u0932\u0947\u0932\u0947 \u092a\u093e\u0923\u0940', 'Approved water': '\u092e\u0902\u091c\u0942\u0930 \u092a\u093e\u0923\u0940', 'Released so far': '\u0906\u0924\u093e\u092a\u0930\u094d\u092f\u0902\u0924 \u0938\u094b\u0921\u0932\u0947\u0932\u0947 \u092a\u093e\u0923\u0940', 'Remaining approved water': '\u0936\u093f\u0932\u094d\u0932\u0915 \u092e\u0902\u091c\u0942\u0930 \u092a\u093e\u0923\u0940',
      'Number of WUA accounts': 'WUA \u0916\u093e\u0924\u094d\u092f\u093e\u0902\u091a\u0940 \u0938\u0902\u0916\u094d\u092f\u093e', 'Number of WRD accounts': 'WRD \u0916\u093e\u0924\u094d\u092f\u093e\u0902\u091a\u0940 \u0938\u0902\u0916\u094d\u092f\u093e', 'Number of WUAs': 'WUA \u091a\u0940 \u0938\u0902\u0916\u094d\u092f\u093e', 'Release cycles and amounts': '\u091c\u0932\u0935\u093f\u0924\u0930\u0923 \u091a\u0915\u094d\u0930 \u0906\u0923\u093f \u092a\u094d\u0930\u092e\u093e\u0923',
      'Looking it up...': '\u0936\u094b\u0927\u093e\u0924 \u0906\u0939\u0947...', 'The assistant could not connect. If your session expired, sign in again.': '\u0938\u0939\u093e\u092f\u094d\u092f\u0915\u093e\u0936\u0940 \u091c\u094b\u0921\u0924\u093e \u0906\u0932\u0947 \u0928\u093e\u0939\u0940. \u0938\u0924\u094d\u0930 \u0938\u0902\u092a\u0932\u0947 \u0905\u0938\u0947\u0932 \u0924\u0930 \u092a\u0941\u0928\u094d\u0939\u093e \u0938\u093e\u0907\u0928 \u0907\u0928 \u0915\u0930\u093e.'
    }
  };
  const selectedLanguage = () => window.sinchaiLanguage?.language?.() || (() => { try { return localStorage.getItem('sinchai-shell-language') || 'en'; } catch { return 'en'; } })();
  const tr = value => chatCopy[selectedLanguage()]?.[value] || value;
  const signIn = document.querySelector('.portal-signin');
  if (signIn) {
    const languages = ['en', 'hi', 'mr'];
    const copy = [["Sign in","Enter your credentials.","Username","Password","Irrigation Water Management","Monitor reservoir availability, WUA water demand and release scheduling."],["\u0938\u093e\u0907\u0928 \u0907\u0928 \u0915\u0930\u0947\u0902","SinchAI \u092e\u0947\u0902 \u092a\u094d\u0930\u0935\u0947\u0936 \u0915\u0947 \u0932\u093f\u090f \u0905\u092a\u0928\u0940 \u091c\u093e\u0928\u0915\u093e\u0930\u0940 \u0926\u0930\u094d\u091c \u0915\u0930\u0947\u0902\u0964","\u0909\u092a\u092f\u094b\u0917\u0915\u0930\u094d\u0924\u093e \u0928\u093e\u092e","\u092a\u093e\u0938\u0935\u0930\u094d\u0921","\u0938\u093f\u0902\u091a\u093e\u0908 \u091c\u0932 \u092a\u094d\u0930\u092c\u0902\u0927\u0928","\u091c\u0932\u093e\u0936\u092f, \u091c\u0932 \u092e\u093e\u0902\u0917 \u0914\u0930 \u091c\u0932 \u0935\u093f\u0924\u0930\u0923 \u0926\u0947\u0916\u0928\u0947 \u0915\u0947 \u0932\u093f\u090f \u0938\u093e\u0907\u0928 \u0907\u0928 \u0915\u0930\u0947\u0902\u0964"],["\u092a\u094d\u0930\u0935\u0947\u0936 \u0915\u0930\u093e","SinchAI \u092e\u0927\u094d\u092f\u0947 \u092a\u094d\u0930\u0935\u0947\u0936 \u0915\u0930\u0923\u094d\u092f\u093e\u0938\u093e\u0920\u0940 \u0906\u092a\u0932\u0940 \u092e\u093e\u0939\u093f\u0924\u0940 \u092d\u0930\u093e.","\u0935\u093e\u092a\u0930\u0915\u0930\u094d\u0924\u093e\u0928\u093e\u0935","\u092a\u093e\u0938\u0935\u0930\u094d\u0921","\u0938\u093f\u0902\u091a\u0928 \u092a\u093e\u0923\u0940 \u0935\u094d\u092f\u0935\u0938\u094d\u0925\u093e\u092a\u0928","\u091c\u0932\u093e\u0936\u092f, \u092a\u093e\u0923\u0940 \u092e\u093e\u0917\u0923\u0940 \u0906\u0923\u093f \u092a\u093e\u0923\u0940 \u0935\u093f\u0924\u0930\u0923 \u092a\u093e\u0939\u0923\u094d\u092f\u093e\u0938\u093e\u0920\u0940 \u092a\u094d\u0930\u0935\u0947\u0936 \u0915\u0930\u093e."]];
    const fields = ['title', 'intro', 'username', 'password', 'eyebrow', 'lede'];
    let selected = 'en';
    try { selected = localStorage.getItem('sinchai-shell-language') || 'en'; } catch {}
    function translate(language) {
      const index = Math.max(0, languages.indexOf(language));
      document.documentElement.lang = languages[index];
      fields.forEach((field, position) => {
        signIn.querySelectorAll('[data-signin-label="' + field + '"]').forEach(node => {
          if (field === 'eyebrow' && node.classList.contains('signin-headline')) {
            const words = copy[index][position].trim().split(/\s+/);
            const solid = document.createElement('span');
            solid.className = 'headline-solid';
            solid.textContent = words.slice(0, -1).join(' ');
            const outline = document.createElement('span');
            outline.className = 'outline';
            outline.textContent = words.at(-1) + (index === 0 ? '.' : '');
            node.replaceChildren(solid, outline);
          } else node.textContent = copy[index][position];
        });
      });
      signIn.querySelectorAll('.portal-language button').forEach(button =>
        button.setAttribute('aria-pressed', String(button.lang === languages[index]))
      );
    }
    // portal-language.js inserts this picker on DOMContentLoaded, so attach
    // the sign-in handler through delegation instead of capturing an empty list.
    document.addEventListener('click', event => {
      const button = event.target.closest('.portal-language button');
      if (!button || !signIn.contains(button)) return;
      try { localStorage.setItem('sinchai-shell-language', button.lang); } catch {}
      translate(button.lang);
    });
    translate(selected);
  }

  const script = document.currentScript;
  const mapLauncher = document.getElementById('mapAsk');
  const role = script.dataset.role;
  const context = script.dataset.context;
  const launcher = mapLauncher || document.createElement('button');
  launcher.type = 'button';
  if (!mapLauncher) launcher.className = 'portal-chat-launcher';
  launcher.setAttribute('aria-expanded', 'false');
  launcher.setAttribute('aria-controls', 'portalAssistant');
  if (!mapLauncher) launcher.innerHTML = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" aria-hidden="true"><rect x="3" y="6" width="18" height="14" rx="5"/><path d="M12 6V3m-4 13c2 2 6 2 8 0"/><circle cx="8" cy="11" r="1"/><circle cx="16" cy="11" r="1"/></svg><span data-chat-label="Ask SinchAI">Ask SinchAI</span>';
  const chat = document.createElement('section');
  chat.id = 'portalAssistant';
  chat.className = 'portal-chat';
  chat.hidden = true;
  chat.setAttribute('aria-labelledby', 'portalAssistantTitle');
  chat.innerHTML = '<header><strong id="portalAssistantTitle" data-chat-label="Ask SinchAI">Ask SinchAI</strong><button type="button" aria-label="Close chat" title="Close chat">&times;</button></header>' +
    '<div class="portal-chat-log" role="log" aria-live="polite"></div>' +
    '<form><input required maxlength="300" aria-label="Your question" placeholder="Type your question"><button type="submit" data-chat-label="Send">Send</button></form>';
  document.body.append(chat);
  if (!mapLauncher) {
    const actions = document.querySelector('.site-header .header-actions');
    if (actions) {
      actions.prepend(launcher);
      chat.classList.add('portal-header-chat');
      launcher.title = tr('Ask SinchAI');
      launcher.setAttribute('aria-label', tr('Ask SinchAI'));
    } else document.body.append(launcher);
  }
  else chat.classList.add('portal-map-chat');
  const log = chat.querySelector('.portal-chat-log');
  const form = chat.querySelector('form');
  const input = form.querySelector('input');
  const send = form.querySelector('button');
  const introText = role === 'wrd' ? 'Ask about the project or saved water records, or choose a topic below.'
    : role === 'guest' ? 'I can help you sign in. Ask about your username, password, or access.'
    : 'Ask about the latest reservoir reading or where to find a feature.';
  function syncChatLanguage() {
    document.documentElement.lang = selectedLanguage();
    chat.querySelectorAll('[data-chat-label]').forEach(node => { node.textContent = tr(node.dataset.chatLabel); });
    if (input) { input.placeholder = tr('Type your question'); input.setAttribute('aria-label', tr('Your question')); }
    const close = chat.querySelector('header button');
    close?.setAttribute('aria-label', tr('Close chat'));
    close?.setAttribute('title', tr('Close chat'));
    const launcherLabel = launcher.querySelector('[data-chat-label]');
    if (launcherLabel) launcherLabel.textContent = tr('Ask SinchAI');
    else if (mapLauncher) Array.from(launcher.childNodes).filter(node => node.nodeType === Node.TEXT_NODE && node.textContent.trim())
      .forEach(node => { node.textContent = ' ' + tr('Ask SinchAI'); });
    if (introLine) introLine.textContent = tr(introText);
    launcher.title = tr('Ask SinchAI');
    launcher.setAttribute('aria-label', tr('Ask SinchAI'));
  }
  document.addEventListener('click', event => {
    if (event.target.closest('.portal-language button')) setTimeout(syncChatLanguage, 0);
  });
  function message(text, question = false, intro = false) {
    const line = document.createElement('p');
    line.textContent = text;
    if (question) line.className = 'portal-chat-question';
    if (intro) line.classList.add('portal-chat-intro');
    log.append(line);
    log.scrollTop = log.scrollHeight;
    return line;
  }
  function showOptions(items, backAction) {
    const wrap = document.createElement('div');
    wrap.className = 'portal-chat-options';
    items.forEach(item => {
      const button = document.createElement('button');
      button.type = 'button'; button.className = 'portal-chat-option'; button.dataset.chatLabel = item.label; button.textContent = tr(item.label);
      button.addEventListener('click', () => { message(tr(item.label), true); item.action(); });
      wrap.append(button);
    });
    if (backAction) {
      const back = document.createElement('button');
      back.type = 'button'; back.className = 'portal-chat-option portal-chat-back'; back.dataset.chatLabel = 'Back'; back.textContent = tr('Back');
      back.addEventListener('click', () => { message(tr('Back'), true); backAction(); });
      wrap.append(back);
    }
    log.append(wrap); log.scrollTop = log.scrollHeight;
  }
  let suppressQuestionEcho = false;
  function ask(question) { input.value = question; suppressQuestionEcho = true; form.requestSubmit(); }
  function showDamOptions() {
    showOptions([
      { label: 'Current live storage', action: () => ask('How much water is in the dam?') },
      { label: 'Previous-year live storage', action: () => ask("What was last year's dam live storage?") },
      { label: 'Gross storage', action: () => ask('What is the dam gross storage?') },
      { label: 'Reservoir level and live percentage', action: () => ask('What is the current dam level?') }
    ], showMainMenu);
  }
  async function showWuaOptions() {
    try {
      const wuas = await json('/wrd/insights/api/assistant/wuas');
      message(tr('Select a WUA:'));
      showOptions(wuas.map(w => ({ label: w.name + ' (' + w.code + ')', action: () => showWuaQuestions(w) })), showMainMenu);
    } catch (e) { message(e.message); }
  }
  function showWuaQuestions(wua) {
    message(tr('Selected WUA:') + ' ' + wua.name + ' (' + wua.code + '). ' + tr('Choose a value:'));
    showOptions([
      { label: 'Entitlement', action: () => ask('What is the entitlement for WUA ' + wua.code + '?') },
      { label: 'Water requested', action: () => ask('How much water was requested by WUA ' + wua.code + '?') },
      { label: 'Approved water', action: () => ask('What is the approved water for WUA ' + wua.code + '?') },
      { label: 'Released so far', action: () => ask('How much water was released for WUA ' + wua.code + '?') },
      { label: 'Remaining approved water', action: () => ask('How much water is remaining for WUA ' + wua.code + '?') }
    ], showWuaOptions);
  }
  function showWrdOptions() {
    showOptions([
      { label: 'Number of WUA accounts', action: () => ask('How many WUA users?') },
      { label: 'Number of WRD accounts', action: () => ask('How many WRD users?') },
      { label: 'Number of WUAs', action: () => ask('How many WUAs are there?') },
      { label: 'Release cycles and amounts', action: () => ask('Show the release cycles') }
    ], showMainMenu);
  }
  function showMainMenu() {
    showOptions([
      { label: 'Dam information', action: showDamOptions },
      { label: 'WUA information', action: showWuaOptions },
      { label: 'WRD and system information', action: showWrdOptions }
    ]);
  }
  const introLine = message(tr(introText), false, true);
  syncChatLanguage();
  if (role === 'wrd') showMainMenu();
  function show(open) {
    chat.hidden = !open;
    launcher.setAttribute('aria-expanded', String(open));
    (open ? input : launcher).focus();
  }
  launcher.addEventListener('click', () => show(chat.hidden));
  chat.querySelector('header button').addEventListener('click', () => show(false));
  chat.addEventListener('keydown', event => {
    if (event.key === 'Escape') { event.stopPropagation(); show(false); }
  });
  async function json(path, options) {
    const response = await fetch(context + path, options);
    if (!response.ok || !response.headers.get('content-type')?.includes('application/json')) {
      throw new Error(tr('The assistant could not connect. If your session expired, sign in again.'));
    }
    return response.json();
  }
  async function answer(question) {
    if (role === 'wrd') {
      const meta = await json('/wrd/insights/api/assistant-token');
      const result = await json('/wrd/insights/api/assistant', {
        method: 'POST', body: new URLSearchParams({ q: question, csrf: meta.csrf })
      });
      return result.handled === false ? null : result;
    }
    if (role === 'guest' && /sign.?in|login|username|password|access|account/i.test(question)) {
      return { text: 'Sign in with the username and password your administrator provided. Contact your administrator if you need access or a password reset.' };
    }
    if (role === 'wua' && /\b(latest|current|reading|level|storage)\b.*\b(dam|reservoir|water)\b|\b(dam|reservoir)\b.*\b(latest|current|reading|level|storage)\b/i.test(question)) {
      const { latest } = await json('/dam-status');
      return { text: latest ? 'Latest reading (' + latest.time + '): reservoir level ' + latest.level + ' m, live storage ' + latest.live + ' MCM.'
        : 'No reservoir reading is available yet.' };
    }
    return null;
  }
  function localizeTable(result, lang, service) {
    if (lang === 'en' || !result.columns?.length) return result;
    const translatableIndices = [];
    result.columns = result.columns.map((label, index) => {
      const source = String(label ?? '');
      if (/status|risk|why|reason/i.test(source)) translatableIndices.push(index);
      return service.translateText(source, lang);
    });
    result.rows?.forEach(row => translatableIndices.forEach(index => {
      if (index < row.length) row[index] = service.translateText(String(row[index] ?? ''), lang);
    }));
    return result;
  }
  let pendingSeasonYear = null;
  let previousPlanList = null;
  form.addEventListener('submit', async event => {
    event.preventDefault();
    const question = input.value.trim();
    if (!question || send.disabled) return;
    input.value = '';
    const menuQuestion = suppressQuestionEcho;
    if (!suppressQuestionEcho) message(question, true);
    suppressQuestionEcho = false;
    const pending = message('Looking it up...');
    send.disabled = true;
    try {
      const service = window.sinchaiLanguage;
      let lang = service.language();
      pending.textContent = service.translateText('Looking it up...', lang);
      const previousSeason = pendingSeasonYear;
      pendingSeasonYear = null;
      const planList = previousPlanList;
      previousPlanList = null;
      let english = question.replace(/\b(?:rlease|relese)\b/gi, 'release');
      if (previousSeason && /^20\d{2}$/.test(english)) {
        english = previousSeason.question + ' ' + previousSeason.season + ' ' + english + '?';
      }
      let reference;
      try {
        // English menu prompts already match the database question handlers. Avoid
        // routing them through the language model, which could rewrite a known query.
        if (!/^[\x00-\x7F]*$/.test(question)) {
          try {
            const intent = await service.model('question', lang, [question]);
            if (['hi','mr','en'].includes(intent.lang)) lang = intent.lang;
            if (typeof intent.english === 'string' && intent.english.trim()) english = intent.english;
          } catch (_) {
            // Project questions can still be answered in their original language.
          }
        }
        const explicitSeasonTotal = /^how much water (?:to release|(?:is )?(?:left|remaining) to release|is (?:scheduled|planned)(?: to release)?)\s+(?:in|for)\s+(?:rabi|kharif|summer)(?:\s+20\d{2})?\s*\??$/i.test(english);
        const planYears = /\byears?\b/i.test(english) && /\bplans?\b/i.test(english);
        const damUpdate = /\b(?:dam|reservoir)\b/i.test(english) && /\b(?:updated|latest reading)\b/i.test(english);
        if (role === 'wua') {
          let intent;
          const requestedCodes = Array.from(english.matchAll(/\bwua\s*#?\s*(\d+)\b/gi), match => match[1]);
          const waterMetric = /\b(?:entitlement|requested|approved|released|remaining|left)\b/i.test(english);
          if (requestedCodes.length && waterMetric) {
            intent = { operation: 'own_water_summary', season: /\b(rabi|kharif|summer)\b/i.exec(english)?.[1],
              year: /\b(20\d{2})\b/.exec(english)?.[1] };
          } else {
            try { intent = await service.model('wua_route', lang, [question]); }
            catch (_) { /* General project help is still available. */ }
          }
          if (intent?.operation === 'own_water_summary') {
            const params = new URLSearchParams({ operation: intent.operation, season: intent.season || '', year: intent.year || '' });
            requestedCodes.forEach(code => params.append('requestedWua', code));
            reference = await json('/wua/assistant-data?' + params);
          } else if (intent?.operation === 'restricted') {
            reference = { text: 'This account can look up water records for its own WUA only.' };
          }
        }
        if (role === 'wrd' && planList && /^(?:so\s+)?(?:show(?: me)?|list)\s+(?:me\s+)?(?:of\s+)?(?:those|these|the same) years\s*[?.!]?$/i.test(english)) {
          reference = await answer(planList);
        }
        if (!reference && role === 'wrd' && (explicitSeasonTotal || planYears || damUpdate)) reference = await answer(english);
        if (!reference && !menuQuestion && role === 'wrd') {
          let routed;
          try { routed = await service.model('route', lang, [question]); }
          catch (_) { /* Existing database and project answers remain available. */ }
          const lookup = typeof routed?.query === 'string' ? routed.query.trim() : '';
          if (lookup && lookup.length <= 300) reference = await answer(lookup);
        }
        if (!reference) reference = await answer(english);
        if (!reference || reference.handled === false) {
          try {
            const project = await service.model('project', lang, [question]);
            reference = { ok: true, handled: true, isProjectAnswer: true,
              text: typeof project.answer === 'string' && project.answer.trim()
                ? project.answer.trim()
                : 'I could not prepare an answer. Please try asking in a different way.' };
          } catch (_) {
            reference = { ok: false, handled: true,
              text: 'The project assistant is unavailable. Start Ollama and make sure the qwen2.5:3b model is installed, then try again.' };
          }
        }
        if (!reference) {
          reference = { ok: true, handled: true, needsHelpChoice: true,
            text: tr('I could not match that to a database question. Choose a project topic below, or ask about dam storage, WUA counts, release cycles, or a WUA by code.'), columns: [], rows: [] };
        } else if (lang !== 'en' && !reference.isProjectAnswer && reference.ok !== false) {
          try {
            const localized = await service.model('reply', lang, [question, JSON.stringify(reference)]);
            if (typeof localized.answer === 'string' && localized.answer.trim()) reference.text = localized.answer.trim();
          } catch (_) {
            // Keep database values visible if response translation is unavailable.
          }
          reference = await localizeTable(reference, lang, service);
        } else reference = await localizeTable(reference, lang, service);
      } catch (error) {
        if (lang === 'en' && !/[\u0900-\u097f]/.test(question)) {
          reference ||= await answer(english);
          reference ||= { ok: true, text: 'The project assistant is temporarily unavailable. Please try again.' };
        }
        else throw new Error(lang === 'mr' ? '\u092e\u093e\u092b \u0915\u0930\u093e, \u0909\u0924\u094d\u0924\u0930 \u0924\u092f\u093e\u0930 \u0915\u0930\u0924\u093e \u0906\u0932\u0947 \u0928\u093e\u0939\u0940. \u0915\u0943\u092a\u092f\u093e \u092a\u0941\u0928\u094d\u0939\u093e \u092a\u094d\u0930\u092f\u0924\u094d\u0928 \u0915\u0930\u093e.' : '\u092e\u093e\u092b \u0915\u0930\u0947\u0902, \u091c\u0935\u093e\u092c \u0924\u0948\u092f\u093e\u0930 \u0928\u0939\u0940\u0902 \u0939\u094b \u0938\u0915\u093e. \u0915\u0943\u092a\u092f\u093e \u092b\u093f\u0930 \u0938\u0947 \u0915\u094b\u0936\u093f\u0936 \u0915\u0930\u0947\u0902.');
      }
      const result = reference;
      const season = /^Which year for (Rabi|Kharif|Summer)\?/i.exec(result.text || '')?.[1];
      if (season) pendingSeasonYear = { season, question: /left|remaining/i.test(english)
        ? 'How much water is left to release in' : 'How much water is scheduled to release in' };
      if (/^These seasons and years have saved seasonal plans\./.test(result.text || '')) {
        previousPlanList = 'Which years have saved seasonal plans?';
      } else if (/^These seasons and years have approved demand and no saved seasonal plan\./.test(result.text || '')) {
        previousPlanList = 'Which years have no plan?';
      }
      pending.textContent = result.text || service.translateText('The assistant could not read the requested records.', lang);
      if (result.needsHelpChoice) showMainMenu();
      if (result.ok !== false && result.rows?.length) {
        const table = document.createElement('table');
        if (result.columns?.length) {
          const header = table.createTHead().insertRow();
          result.columns.forEach(label => {
            const cell = document.createElement('th');
            cell.scope = 'col';
            cell.textContent = label;
            header.append(cell);
          });
        }
        const body = table.createTBody();
        result.rows.slice(0, 12).forEach(values => {
          const row = body.insertRow();
          values.forEach(value => { row.insertCell().textContent = value; });
        });
        log.append(table);
      }
    } catch (error) {
      pending.textContent = error.message;
    } finally {
      send.disabled = false;
      log.scrollTop = log.scrollHeight;
    }
  });
})();

