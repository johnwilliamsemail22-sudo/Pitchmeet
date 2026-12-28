(() => {
  const STORAGE_KEY = 'pitchmeet_ai_instructions_v2';

  const state = {
    view: 'lobby', // 'lobby' | 'chat' | 'call'
    role: 'host',
    roomCode: '',
    inviteUrl: '',
    micMuted: false,
    camOn: true,
    facingMode: 'user',
    screenSharing: false,
    copilotSize: 'compact', // 'collapsed' | 'compact' | 'expanded'
    speaker: 'client',
    messages: [], // { role: 'user' | 'client' | 'assistant', text: string, streaming?: boolean }
    goal: '',
    behavior: '',
    offerSummary: '',
    focusNotes: '',
    stream: null,
    screenStream: null,
    recognition: null,
    isListening: false,
    isHoldingMe: false,
    wasHoldingDuringSpeech: false,
    holdGraceUntil: 0,
    lastInterim: '',
    chatVoiceActive: false,
    abortCtrl: null,
    timerHandle: null,
    seconds: 0,
    deferredInstallPrompt: null,
  };

  // Elements
  const lobbyScreen = document.getElementById('lobby-screen');
  const chatScreen = document.getElementById('chat-screen');
  const callScreen = document.getElementById('call-screen');
  const newMeetingBtn = document.getElementById('new-meeting-btn');
  const openChatBtn = document.getElementById('open-chat-btn');
  const joinForm = document.getElementById('join-form');
  const joinInput = document.getElementById('join-input');
  const joinBtn = document.getElementById('join-btn');
  const installBtn = document.getElementById('install-pwa-btn');
  const briefCard = document.getElementById('offer-brief-card');
  const briefPreview = document.getElementById('brief-preview');

  // Chat screen elements
  const chatBackBtn = document.getElementById('chat-back-btn');
  const chatGoalSubtitle = document.getElementById('chat-goal-subtitle');
  const chatSettingsBtn = document.getElementById('chat-settings-btn');
  const chatClearBtn = document.getElementById('chat-clear-btn');
  const chatThread = document.getElementById('chat-thread');
  const chatEmpty = document.getElementById('chat-empty');
  const chatMessagesEl = document.getElementById('chat-messages');
  const chatVoiceStatus = document.getElementById('chat-voice-status');
  const chatVoiceBtn = document.getElementById('chat-voice-btn');
  const chatForm = document.getElementById('chat-form');
  const chatInput = document.getElementById('chat-input');

  // Call screen elements
  const roomChip = document.getElementById('room-chip');
  const roomCodeLabel = document.getElementById('room-code-label');
  const callTimer = document.getElementById('call-timer');
  const shareBtn = document.getElementById('share-btn');
  const participantBadge = document.getElementById('participant-badge');
  const remotePlaceholder = document.getElementById('remote-placeholder');
  const screenShareVideo = document.getElementById('screen-share-video');
  const selfTile = document.getElementById('self-tile');
  const selfVideo = document.getElementById('self-video');
  const selfFallback = document.getElementById('self-fallback');

  const coachDrawer = document.getElementById('coach-drawer');
  const coachToggleArea = document.getElementById('coach-toggle-area');
  const coachBody = document.getElementById('coach-body');
  const coachSizeBtn = document.getElementById('coach-size-btn');
  const coachChevronBtn = document.getElementById('coach-chevron-btn');
  const chevronIcon = document.getElementById('chevron-icon');
  const coachSettingsBtn = document.getElementById('coach-settings-btn');
  const coachProgress = document.getElementById('coach-progress');
  const coachStage = document.getElementById('coach-stage');
  const listenDot = document.getElementById('listen-dot');
  const holdMeBtn = document.getElementById('hold-me-btn');
  const holdMeLabel = document.getElementById('hold-me-label');
  const callMessagesEl = document.getElementById('call-messages');
  const transcriptLine = document.getElementById('transcript-line');
  const quoteForm = document.getElementById('quote-form');
  const quoteInput = document.getElementById('quote-input');
  const speakerToggle = document.getElementById('speaker-toggle');

  const micBtn = document.getElementById('mic-btn');
  const micIconOn = document.getElementById('mic-icon-on');
  const micIconOff = document.getElementById('mic-icon-off');
  const camBtn = document.getElementById('cam-btn');
  const camIconOn = document.getElementById('cam-icon-on');
  const camIconOff = document.getElementById('cam-icon-off');
  const screenBtn = document.getElementById('screen-btn');
  const endBtn = document.getElementById('end-btn');

  // Modal elements
  const contextModal = document.getElementById('context-modal');
  const goalInput = document.getElementById('goal-input');
  const behaviorInput = document.getElementById('behavior-input');
  const offerInput = document.getElementById('offer-input');
  const notesInput = document.getElementById('notes-input');
  const modalCancel = document.getElementById('modal-cancel');
  const modalSave = document.getElementById('modal-save');
  const guestLeftScreen = document.getElementById('guest-left-screen');
  const guestLeftCode = document.getElementById('guest-left-code');
  const guestRejoinBtn = document.getElementById('guest-rejoin-btn');
  const toastEl = document.getElementById('toast');

  let toastTimer = null;
  function showToast(msg) {
    toastEl.textContent = msg;
    toastEl.classList.remove('hidden');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toastEl.classList.add('hidden'), 2200);
  }

  function loadSettings() {
    try {
      const saved = JSON.parse(localStorage.getItem(STORAGE_KEY) || '{}');
      state.goal = saved.goal || '';
      state.behavior = saved.behavior || '';
      state.offerSummary = saved.offerSummary || '';
      state.focusNotes = saved.focusNotes || '';
    } catch {
      // ignore storage errors
    }
    syncSettingsPreviews();
  }

  function syncSettingsPreviews() {
    const summary = state.goal || state.offerSummary || 'Tell the AI your goal & how to respond';
    briefPreview.textContent = summary;
    chatGoalSubtitle.textContent = state.goal || 'Ask anything or customize my style';
  }

  function saveSettings() {
    state.goal = goalInput.value.trim();
    state.behavior = behaviorInput.value.trim();
    state.offerSummary = offerInput.value.trim();
    state.focusNotes = notesInput.value.trim();
    try {
      localStorage.setItem(
        STORAGE_KEY,
        JSON.stringify({
          goal: state.goal,
          behavior: state.behavior,
          offerSummary: state.offerSummary,
          focusNotes: state.focusNotes,
        })
      );
    } catch {
      // ignore
    }
    syncSettingsPreviews();
    contextModal.classList.add('hidden');
    showToast('AI instructions saved');
  }

  function openSettingsModal() {
    goalInput.value = state.goal;
    behaviorInput.value = state.behavior;
    offerInput.value = state.offerSummary;
    notesInput.value = state.focusNotes;
    contextModal.classList.remove('hidden');
  }

  function generateCode() {
    const chars = 'abcdefghjkmnpqrstuvwxyz23456789';
    const block = (n) =>
      Array.from({ length: n }, () => chars[Math.floor(Math.random() * chars.length)]).join('');
    return `${block(3)}-${block(3)}`;
  }

  function extractCode(raw) {
    const clean = (raw || '').trim();
    if (!clean) return null;
    const match = clean.match(/(?:\/m\/|join[=/]|m=)([a-z0-9-]{3,20})/i);
    const val = match ? match[1] : clean;
    const sanitized = val.toLowerCase().replace(/[^a-z0-9-]/g, '').slice(0, 20);
    return sanitized.length >= 3 ? sanitized : null;
  }

  async function copyText(text) {
    try {
      await navigator.clipboard.writeText(text);
    } catch {
      const ta = document.createElement('textarea');
      ta.value = text;
      document.body.appendChild(ta);
      ta.select();
      document.execCommand('copy');
      document.body.removeChild(ta);
    }
  }

  function formatTime(secs) {
    const m = String(Math.floor(secs / 60)).padStart(2, '0');
    const s = String(secs % 60).padStart(2, '0');
    return `${m}:${s}`;
  }

  function renderMessages() {
    if (!chatMessagesEl || !callMessagesEl) return;
    if (state.role === 'guest') return;
    // Full Chat view
    chatEmpty.classList.toggle('hidden', state.messages.length > 0);
    chatMessagesEl.innerHTML = '';
    for (const msg of state.messages) {
      chatMessagesEl.appendChild(createBubbleNode(msg, false));
    }
    chatThread.scrollTop = chatThread.scrollHeight;

    // Compact Call view
    callMessagesEl.innerHTML = '';
    if (state.messages.length === 0) {
      const hint = document.createElement('div');
      hint.className = 'call-empty-hint';
      hint.textContent = "Listening for the client. Hold the button below whenever YOU talk so the AI knows it's you.";
      callMessagesEl.appendChild(hint);
    } else {
      for (const msg of state.messages.slice(-16)) {
        callMessagesEl.appendChild(createBubbleNode(msg, true));
      }
    }
    callMessagesEl.scrollTop = callMessagesEl.scrollHeight;
  }

  function createBubbleNode(msg, compact) {
    const row = document.createElement('div');
    row.className = `msg-row ${msg.role}`;
    const bubble = document.createElement('div');
    bubble.className = `msg-bubble ${msg.role}${compact ? ' compact' : ''}`;
    if (msg.role === 'client') {
      const kicker = document.createElement('span');
      kicker.className = 'msg-kicker';
      kicker.textContent = 'CLIENT';
      bubble.appendChild(kicker);
    }
    const textNode = document.createTextNode(
      !msg.text && msg.streaming ? 'Thinking…' : msg.streaming ? `${msg.text} ▍` : msg.text
    );
    bubble.appendChild(textNode);
    row.appendChild(bubble);
    return row;
  }

  function buildSmartFallbackReply(promptText, isClientTurn) {
    const lower = promptText.toLowerCase();
    const offerBit = state.offerSummary ? ` (${state.offerSummary})` : '';
    if (/price|cost|budget|expensive|much|quote|\$/.test(lower)) {
      return isClientTurn
        ? `Say: "It's a simple flat fee${offerBit} — zero surprise costs, and most owners make it back with just 2–3 new customers. Want me to send over the quick 1-page breakdown?"`
        : `Lead with the outcome, state the flat fee clearly, and offer a simple next step:\n\n"Most clients make it back in 2–3 new jobs. Want to lock in a kickoff slot or split it in two?"`;
    }
    if (/close|ready|yes|start|sign|deal|book|next/.test(lower)) {
      return `Say: "Awesome — let's keep it simple. I'll send the quick recap and kickoff link right now, and we can start this week. Does your best email work?"`;
    }
    if (/think|later|email|send|spouse|partner|not sure|busy/.test(lower)) {
      return `Say: "Totally fair, zero pressure. I'll send a short 3-bullet recap today. Would a quick 10-minute check-in on Thursday work so it doesn't get lost?"`;
    }
    if (/shorter|short|brief/.test(lower)) {
      return `Say: "Happy to keep it simple — I'll handle the heavy lifting, zero downtime, and we can get you live fast. Ready to lock a start date?"`;
    }
    if (/time|long|week|launch|when/.test(lower)) {
      return `Say: "Usually about two weeks from kickoff, and your current site stays live the whole time with zero downtime. When were you hoping to have it ready?"`;
    }
    if (isClientTurn) {
      return `Say: "Great question — the short answer is we handle the whole setup so you get a faster, cleaner result without losing focus on your business. Does that solve what you were worried about?"\n\n(Add GEMINI_API_KEY in Vercel for full live ChatGPT-style Gemini replies!)`;
    }
    return `Got it! I'm following your goal${state.goal ? ` ("${state.goal}")` : ''}. Add GEMINI_API_KEY in Vercel Environment Variables to unlock full live streaming Gemini answers about anything — or tap Answer them / Close it anytime during a call.`;
  }

  async function askAi(promptForAi, { isClientTurn = false, isInCall = false } = {}) {
    if (state.abortCtrl) {
      state.abortCtrl.abort();
    }
    const historySnapshot = state.messages
      .filter((m) => !m.streaming && m.text)
      .slice(-14)
      .map((m) => ({ role: m.role, text: m.text }));

    const assistantMsg = { role: 'assistant', text: '', streaming: true };
    state.messages.push(assistantMsg);
    renderMessages();

    coachProgress.classList.remove('hidden');
    coachStage.textContent = 'Typing…';
    const ctrl = new AbortController();
    state.abortCtrl = ctrl;

    try {
      const res = await fetch('/api/coach', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        signal: ctrl.signal,
        body: JSON.stringify({
          goal: state.goal,
          behavior: state.behavior,
          offerSummary: state.offerSummary,
          focusNotes: state.focusNotes,
          messages: historySnapshot,
          prompt: promptForAi,
          isInCall,
        }),
      });

      if (!res.ok || !res.body) {
        throw new Error('fallback');
      }

      const reader = res.body.getReader();
      const decoder = new TextDecoder();
      let full = '';
      while (true) {
        const { value, done } = await reader.read();
        if (done) break;
        const chunk = decoder.decode(value, { stream: true });
        if (chunk) {
          full += chunk;
          assistantMsg.text = full;
          renderMessages();
        }
      }
      assistantMsg.text = full.trim() || buildSmartFallbackReply(promptForAi, isClientTurn);
      assistantMsg.streaming = false;
    } catch (err) {
      if (err && err.name === 'AbortError') {
        state.messages = state.messages.filter((m) => m !== assistantMsg);
        renderMessages();
        return;
      }
      assistantMsg.text = buildSmartFallbackReply(promptForAi, isClientTurn);
      assistantMsg.streaming = false;
    } finally {
      if (state.abortCtrl === ctrl) state.abortCtrl = null;
      coachProgress.classList.add('hidden');
      coachStage.textContent = state.micMuted ? 'Muted' : 'Listening';
      renderMessages();
    }
  }

  function sendUserChat(raw) {
    const text = (raw || '').trim();
    if (!text) return;
    state.messages.push({ role: 'user', text });
    if (state.messages.length > 40) state.messages = state.messages.slice(-40);
    renderMessages();
    askAi(text, { isClientTurn: false, isInCall: state.view === 'call' });
  }

  function handleClientUtterance(raw) {
    const text = (raw || '').trim();
    if (!text) return;
    state.messages.push({ role: 'client', text });
    if (state.messages.length > 40) state.messages = state.messages.slice(-40);
    renderMessages();
    const prompt = `[Client just said]: "${text}"\nRespond fast to what they ACTUALLY said: answer their question directly with natural words I can say right now, handle their objection, or help close if they seem ready. Do NOT keep spamming questions.`;
    askAi(prompt, { isClientTurn: true, isInCall: true });
  }

  function handleMySpokenUtterance(raw) {
    const text = (raw || '').trim();
    if (!text) return;
    state.messages.push({ role: 'user', text: `Me: ${text}` });
    if (state.messages.length > 40) state.messages = state.messages.slice(-40);
    renderMessages();
  }

  function updateListenIndicators() {
    if (state.role === 'guest' || !listenDot.isConnected) return;
    listenDot.classList.remove('active', 'client');
    coachStage.classList.remove('holding', 'paused');
    if (state.isHoldingMe) {
      listenDot.classList.add('active');
      coachStage.textContent = 'You talking';
      coachStage.classList.add('holding');
      holdMeBtn.classList.add('holding');
      holdMeLabel.textContent = 'Speaking as YOU… release when done';
    } else {
      holdMeBtn.classList.remove('holding');
      if (state.micMuted) {
        coachStage.textContent = 'Muted';
        coachStage.classList.add('paused');
        holdMeLabel.textContent = 'Hold when I speak (mic muted)';
      } else if (state.isListening) {
        listenDot.classList.add('client');
        coachStage.textContent = 'Client mic';
        holdMeLabel.textContent = 'Hold when I speak · Now hearing: Client';
      } else {
        coachStage.textContent = 'Tap to listen';
        coachStage.classList.add('paused');
        holdMeLabel.textContent = 'Hold when I speak (tap pill to listen)';
      }
    }
  }

  function setHoldingMe(holding) {
    if (state.isHoldingMe === holding) return;
    state.isHoldingMe = holding;
    if (holding) {
      state.wasHoldingDuringSpeech = true;
      state.holdGraceUntil = 0;
      if (navigator.vibrate) {
        try { navigator.vibrate(18); } catch {}
      }
      if (state.view === 'call' && state.role === 'host' && !state.micMuted && !state.isListening) {
        startSpeechListening('call');
      }
    } else {
      state.holdGraceUntil = Date.now() + 2200;
    }
    updateListenIndicators();
  }

  async function startLocalMedia() {
    if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
      selfFallback.classList.remove('hidden');
      return;
    }
    try {
      if (state.stream) {
        state.stream.getTracks().forEach((t) => t.stop());
      }
      state.stream = await navigator.mediaDevices.getUserMedia({
        video: { facingMode: state.facingMode },
        audio: true,
      });
      selfVideo.srcObject = state.stream;
      applyMediaToggles();
    } catch {
      selfFallback.classList.remove('hidden');
    }
  }

  function applyMediaToggles() {
    if (state.stream) {
      state.stream.getAudioTracks().forEach((t) => {
        t.enabled = !state.micMuted;
      });
      state.stream.getVideoTracks().forEach((t) => {
        t.enabled = state.camOn;
      });
      selfFallback.classList.toggle('hidden', state.camOn && state.stream.getVideoTracks().length > 0);
    } else {
      selfFallback.classList.remove('hidden');
    }
    micBtn.classList.toggle('inverted', state.micMuted);
    micIconOn.classList.toggle('hidden', state.micMuted);
    micIconOff.classList.toggle('hidden', !state.micMuted);

    camBtn.classList.toggle('inverted', !state.camOn);
    camIconOn.classList.toggle('hidden', !state.camOn);
    camIconOff.classList.toggle('hidden', state.camOn);

    listenDot.classList.toggle('active', !state.micMuted && state.role === 'host');
    if (state.micMuted) coachStage.textContent = 'Muted';
  }

  async function toggleScreenShare() {
    if (state.screenSharing) {
      stopScreenShare();
      return;
    }
    if (!navigator.mediaDevices || !navigator.mediaDevices.getDisplayMedia) {
      showToast('Screen sharing not supported in this browser');
      return;
    }
    try {
      const s = await navigator.mediaDevices.getDisplayMedia({ video: true });
      state.screenStream = s;
      state.screenSharing = true;
      screenShareVideo.srcObject = s;
      screenShareVideo.classList.remove('hidden');
      remotePlaceholder.classList.add('hidden');
      screenBtn.classList.add('active');
      s.getVideoTracks()[0].addEventListener('ended', stopScreenShare);
    } catch {
      state.screenSharing = false;
    }
  }

  function stopScreenShare() {
    if (state.screenStream) {
      state.screenStream.getTracks().forEach((t) => t.stop());
      state.screenStream = null;
    }
    state.screenSharing = false;
    screenShareVideo.classList.add('hidden');
    remotePlaceholder.classList.remove('hidden');
    screenBtn.classList.remove('active');
  }

  function startSpeechListening(mode) {
    const SpeechRec = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!SpeechRec) {
      showToast('Live voice input not supported in this browser');
      return;
    }
    if (mode === 'call' && (state.role !== 'host' || state.micMuted)) return;

    try {
      stopSpeechListening();
      const rec = new SpeechRec();
      rec.continuous = true;
      rec.interimResults = true;
      rec.lang = navigator.language || 'en-US';
      rec.onstart = () => {
        if (mode === 'call') {
          state.isListening = true;
          updateListenIndicators();
        } else {
          chatVoiceBtn.classList.add('listening');
          chatVoiceStatus.classList.remove('hidden');
        }
      };
      rec.onresult = (event) => {
        let interim = '';
        for (let i = event.resultIndex; i < event.results.length; i++) {
          const phrase = event.results[i][0].transcript.trim();
          if (event.results[i].isFinal && phrase) {
            state.lastInterim = '';
            if (mode === 'chat') {
              chatVoiceStatus.textContent = 'Listening — speak naturally…';
              sendUserChat(phrase);
            } else {
              transcriptLine.classList.add('hidden');
              const now = Date.now();
              const spokenByMe =
                state.isHoldingMe ||
                state.wasHoldingDuringSpeech ||
                now <= state.holdGraceUntil;
              state.wasHoldingDuringSpeech = state.isHoldingMe;
              if (spokenByMe && !state.isHoldingMe) {
                state.holdGraceUntil = 0;
              }
              if (spokenByMe) {
                handleMySpokenUtterance(phrase);
              } else {
                handleClientUtterance(phrase);
              }
            }
          } else {
            interim += phrase + ' ';
          }
        }
        state.lastInterim = interim.trim();
        if (state.lastInterim) {
          if (mode === 'chat') {
            chatVoiceStatus.textContent = state.lastInterim;
          } else {
            transcriptLine.textContent = state.isHoldingMe
              ? `You: ${state.lastInterim}`
              : state.lastInterim;
            transcriptLine.classList.remove('hidden');
          }
        }
      };
      rec.onend = () => {
        if (mode === 'call') {
          state.isListening = false;
        }
        const shouldRestart =
          (mode === 'call' && state.view === 'call' && state.role === 'host' && !state.micMuted) ||
          (mode === 'chat' && state.view === 'chat' && state.chatVoiceActive);
        if (shouldRestart) {
          setTimeout(() => startSpeechListening(mode), 180);
        } else if (mode === 'call') {
          updateListenIndicators();
        }
      };
      rec.onerror = (ev) => {
        if (ev && ev.error === 'not-allowed') {
          state.isListening = false;
          updateListenIndicators();
          showToast('Allow mic permission to listen');
          return;
        }
        if (mode === 'call') {
          state.isListening = false;
          updateListenIndicators();
        } else {
          chatVoiceBtn.classList.remove('listening');
          chatVoiceStatus.classList.add('hidden');
        }
      };
      rec.start();
      state.recognition = rec;
    } catch {
      state.isListening = false;
      updateListenIndicators();
    }
  }

  function stopSpeechListening() {
    if (state.recognition) {
      try {
        state.recognition.onend = null;
        state.recognition.stop();
      } catch {
        // ignore
      }
      state.recognition = null;
    }
    state.isListening = false;
    state.isHoldingMe = false;
    updateListenIndicators();
    chatVoiceBtn.classList.remove('listening');
    chatVoiceStatus.classList.add('hidden');
  }

  function applyCopilotSize() {
    coachBody.classList.toggle('hidden', state.copilotSize === 'collapsed');
    coachBody.classList.toggle('expanded', state.copilotSize === 'expanded');
    coachSizeBtn.classList.toggle('hidden', state.copilotSize === 'collapsed');
    chevronIcon.style.transform = state.copilotSize === 'collapsed' ? 'rotate(180deg)' : 'rotate(0deg)';
  }

  function showView(view) {
    state.view = view;
    if (lobbyScreen && lobbyScreen.isConnected) lobbyScreen.classList.toggle('hidden', view !== 'lobby');
    if (chatScreen && chatScreen.isConnected) chatScreen.classList.toggle('hidden', view !== 'chat');
    callScreen.classList.toggle('hidden', view !== 'call');
    if (guestLeftScreen) guestLeftScreen.classList.toggle('hidden', view !== 'guest-left');
  }

  function openChat() {
    stopSpeechListening();
    state.chatVoiceActive = false;
    renderMessages();
    showView('chat');
  }

  function lockdownGuestDom() {
    document.title = 'Video Call';
    // Physically remove all non-call / AI elements so guests see zero trace of AI
    if (coachDrawer && coachDrawer.isConnected) coachDrawer.remove();
    if (chatScreen && chatScreen.isConnected) chatScreen.remove();
    if (contextModal && contextModal.isConnected) contextModal.remove();
    if (lobbyScreen && lobbyScreen.isConnected) lobbyScreen.remove();
  }

  function enterCall(roomCode, role) {
    state.roomCode = roomCode;
    state.role = role;
    state.inviteUrl = `${window.location.origin}/m/${roomCode}`;
    state.micMuted = false;
    state.camOn = true;
    state.seconds = 0;
    state.copilotSize = 'compact';
    state.isHoldingMe = false;
    state.wasHoldingDuringSpeech = false;
    state.holdGraceUntil = 0;

    roomCodeLabel.textContent = roomCode;
    callTimer.textContent = '00:00';
    participantBadge.textContent = role === 'host' ? 'Client' : 'Host';
    if (transcriptLine && transcriptLine.isConnected) transcriptLine.classList.add('hidden');

    if (role === 'guest') {
      lockdownGuestDom();
      showView('call');
    } else {
      if (coachDrawer && coachDrawer.isConnected) coachDrawer.classList.remove('hidden');
      applyCopilotSize();
      renderMessages();
      showView('call');
    }

    startLocalMedia();
    clearInterval(state.timerHandle);
    state.timerHandle = setInterval(() => {
      state.seconds += 1;
      callTimer.textContent = formatTime(state.seconds);
    }, 1000);

    if (role === 'host') {
      copyText(state.inviteUrl);
      showToast('Invite link copied');
      startSpeechListening('call');
    }
  }

  function endCall() {
    clearInterval(state.timerHandle);
    stopSpeechListening();
    stopScreenShare();
    if (state.stream) {
      state.stream.getTracks().forEach((t) => t.stop());
      state.stream = null;
    }
    if (state.role === 'guest') {
      guestLeftCode.textContent = `Meeting code: ${state.roomCode}`;
      showView('guest-left');
    } else {
      showView('lobby');
    }
  }

  // Event bindings
  newMeetingBtn.addEventListener('click', () => enterCall(generateCode(), 'host'));
  openChatBtn.addEventListener('click', openChat);

  joinInput.addEventListener('input', () => {
    joinBtn.disabled = !joinInput.value.trim();
  });

  joinForm.addEventListener('submit', (e) => {
    e.preventDefault();
    const code = extractCode(joinInput.value);
    if (!code) {
      showToast('Enter a valid meeting code or link');
      return;
    }
    joinInput.value = '';
    joinBtn.disabled = true;
    enterCall(code, 'guest');
  });

  // Chat screen events
  chatBackBtn.addEventListener('click', () => {
    state.chatVoiceActive = false;
    stopSpeechListening();
    showView('lobby');
  });
  chatSettingsBtn.addEventListener('click', openSettingsModal);
  chatClearBtn.addEventListener('click', () => {
    if (state.abortCtrl) state.abortCtrl.abort();
    state.messages = [];
    renderMessages();
  });
  chatVoiceBtn.addEventListener('click', () => {
    state.chatVoiceActive = !state.chatVoiceActive;
    if (state.chatVoiceActive) startSpeechListening('chat');
    else stopSpeechListening();
  });
  chatForm.addEventListener('submit', (e) => {
    e.preventDefault();
    const text = chatInput.value.trim();
    if (!text) return;
    chatInput.value = '';
    sendUserChat(text);
  });
  document.querySelectorAll('.starter-btn').forEach((btn) => {
    btn.addEventListener('click', () => sendUserChat(btn.dataset.prompt || btn.textContent));
  });

  // Call screen events
  roomChip.addEventListener('click', () => {
    copyText(state.inviteUrl);
    showToast('Invite link copied');
  });
  shareBtn.addEventListener('click', async () => {
    if (navigator.share) {
      try {
        await navigator.share({
          title: 'Video call',
          text: `Join my video call: ${state.inviteUrl}`,
          url: state.inviteUrl,
        });
        return;
      } catch {
        // user canceled
      }
    }
    copyText(state.inviteUrl);
    showToast('Invite link copied');
  });
  guestRejoinBtn.addEventListener('click', () => enterCall(state.roomCode, 'guest'));

  selfTile.addEventListener('click', async () => {
    state.facingMode = state.facingMode === 'user' ? 'environment' : 'user';
    await startLocalMedia();
  });

  micBtn.addEventListener('click', () => {
    state.micMuted = !state.micMuted;
    applyMediaToggles();
    if (state.micMuted) stopSpeechListening();
    else startSpeechListening('call');
  });

  camBtn.addEventListener('click', () => {
    state.camOn = !state.camOn;
    applyMediaToggles();
  });

  screenBtn.addEventListener('click', toggleScreenShare);
  endBtn.addEventListener('click', endCall);

  const toggleCollapse = () => {
    state.copilotSize = state.copilotSize === 'collapsed' ? 'compact' : 'collapsed';
    applyCopilotSize();
  };
  coachToggleArea.addEventListener('click', toggleCollapse);
  coachChevronBtn.addEventListener('click', toggleCollapse);
  coachStage.addEventListener('click', (e) => {
    e.stopPropagation();
    if (state.micMuted) {
      state.micMuted = false;
      applyMediaToggles();
    }
    startSpeechListening('call');
  });
  holdMeBtn.addEventListener('pointerdown', (e) => {
    e.preventDefault();
    try { holdMeBtn.setPointerCapture(e.pointerId); } catch {}
    setHoldingMe(true);
  });
  ['pointerup', 'pointercancel', 'lostpointercapture'].forEach((evt) => {
    holdMeBtn.addEventListener(evt, () => setHoldingMe(false));
  });
  holdMeBtn.addEventListener('contextmenu', (e) => e.preventDefault());
  coachSizeBtn.addEventListener('click', () => {
    state.copilotSize = state.copilotSize === 'expanded' ? 'compact' : 'expanded';
    applyCopilotSize();
  });
  coachSettingsBtn.addEventListener('click', openSettingsModal);
  briefCard.addEventListener('click', openSettingsModal);

  modalCancel.addEventListener('click', () => contextModal.classList.add('hidden'));
  modalSave.addEventListener('click', saveSettings);
  document.querySelectorAll('.preset-pill').forEach((btn) => {
    btn.addEventListener('click', () => {
      behaviorInput.value = btn.dataset.preset || '';
    });
  });

  speakerToggle.addEventListener('click', () => {
    state.speaker = state.speaker === 'client' ? 'me' : 'client';
    speakerToggle.textContent = state.speaker === 'client' ? 'Client' : 'Ask AI';
    speakerToggle.classList.toggle('client', state.speaker === 'client');
    speakerToggle.classList.toggle('me', state.speaker === 'me');
    quoteInput.placeholder = state.speaker === 'client' ? 'What did they say?' : 'Ask AI anything…';
  });

  document.querySelectorAll('.qchip').forEach((btn) => {
    btn.addEventListener('click', () => {
      const lastClient = [...state.messages].reverse().find((m) => m.role === 'client');
      const label = btn.dataset.action || btn.textContent;
      const basePrompt = btn.dataset.prompt || label;
      const prompt = lastClient ? `${basePrompt}\nLast thing client said: "${lastClient.text}"` : basePrompt;
      state.messages.push({ role: 'user', text: label });
      renderMessages();
      askAi(prompt, { isClientTurn: false, isInCall: true });
    });
  });

  quoteForm.addEventListener('submit', (e) => {
    e.preventDefault();
    const text = quoteInput.value.trim();
    if (!text) return;
    quoteInput.value = '';
    if (state.speaker === 'client') handleClientUtterance(text);
    else sendUserChat(text);
  });

  // PWA Install Prompt
  window.addEventListener('beforeinstallprompt', (e) => {
    e.preventDefault();
    state.deferredInstallPrompt = e;
    installBtn.classList.remove('hidden');
  });

  installBtn.addEventListener('click', async () => {
    if (!state.deferredInstallPrompt) return;
    state.deferredInstallPrompt.prompt();
    await state.deferredInstallPrompt.userChoice;
    state.deferredInstallPrompt = null;
    installBtn.classList.add('hidden');
  });

  if ('serviceWorker' in navigator) {
    window.addEventListener('load', () => {
      navigator.serviceWorker.register('/sw.js').catch(() => {});
    });
  }

  // Handle short clean client invite links (/m/<code>, /join/<code>, ?m=<code>, ?join=<code>)
  loadSettings();
  const params = new URLSearchParams(window.location.search);
  const queryJoin = params.get('m') || params.get('join');
  const pathMatch = window.location.pathname.match(/\/(?:m|join)\/([a-z0-9-]+)/i);
  const incomingCode = queryJoin || (pathMatch && pathMatch[1]);
  if (incomingCode) {
    const clean = extractCode(incomingCode);
    if (clean) enterCall(clean, 'guest');
  }
})();
