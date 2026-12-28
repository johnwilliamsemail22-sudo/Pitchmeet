function buildSystemInstruction({ goal, behavior, offerSummary, focusNotes, isInCall }) {
  const userGoal = (goal || '').trim() ||
    'Help the user win conversations, answer questions clearly, handle objections, and close smoothly.';
  const userBehavior = (behavior || '').trim() ||
    'Be warm, sharp, natural, and direct. Keep answers short and ready to say out loud. Only ask a question when you truly need info—never spam questions.';
  const offer = (offerSummary || '').trim();
  const notes = (focusNotes || '').trim();

  let sys = `You are the user's fast, personal AI copilot and chat assistant (just like talking to a sharp friend / ChatGPT).

USER'S GOAL:
${userGoal}

HOW YOU MUST BEHAVE:
${userBehavior}`;

  if (offer) sys += `\n\nUSER'S OFFER / CONTEXT:\n${offer}`;
  if (notes) sys += `\n\nEXTRA NOTES / OBJECTIONS:\n${notes}`;

  sys += `\n\nCRITICAL RULES:
- Listen carefully to what was ACTUALLY said.
- If a client asks a question, raises a doubt, or hesitates: ANSWER IT DIRECTLY right away with exact natural words the user can say (e.g., start with "Say: ...").
- If the client sounds interested, agrees, or asks next steps: help CLOSE naturally with a simple next step. Do NOT keep asking discovery questions.
- NEVER default to endless lists of questions. Only suggest a single question if it genuinely unlocks the answer.
- If the user chats with you directly about ANY topic (strategy, rewriting, roleplay, changing how you behave, general questions), respond freely and helpfully like ChatGPT.`;

  if (isInCall) {
    sys += '\n- You are inside a LIVE call right now: keep replies ultra-fast and compact (1–4 short lines, max ~55 words unless asked for more).';
  } else {
    sys += '\n- Keep replies clear, concise, and natural—no robotic bullet walls.';
  }
  return sys;
}

function buildContents(messages, incomingPrompt) {
  const recent = Array.isArray(messages)
    ? messages.filter((m) => m && m.text && String(m.text).trim()).slice(-14)
    : [];

  const contents = [];
  for (const msg of recent) {
    const text = msg.role === 'client' ? `[Client said]: ${msg.text}` : String(msg.text);
    if (msg.role === 'assistant') {
      if (contents.length > 0 && contents[contents.length - 1].role === 'user') {
        contents.push({ role: 'model', parts: [{ text }] });
      }
    } else if (contents.length > 0 && contents[contents.length - 1].role === 'user') {
      contents[contents.length - 1].parts[0].text += `\n${text}`;
    } else {
      contents.push({ role: 'user', parts: [{ text }] });
    }
  }
  if (contents.length > 0 && contents[contents.length - 1].role === 'user') {
    contents[contents.length - 1].parts[0].text += `\n${incomingPrompt}`;
  } else {
    contents.push({ role: 'user', parts: [{ text: incomingPrompt }] });
  }
  return contents;
}

export default async function handler(req, res) {
  if (req.method !== 'POST') {
    return res.status(405).json({ error: 'Method not allowed' });
  }

  const apiKey = process.env.GEMINI_API_KEY;
  if (!apiKey) {
    return res.status(503).json({
      error: 'live_ai_unconfigured',
      message: 'Set GEMINI_API_KEY in Vercel Environment Variables to enable live Gemini streaming chat.'
    });
  }

  try {
    const body = typeof req.body === 'string' ? JSON.parse(req.body || '{}') : (req.body || {});
    const {
      goal = '',
      behavior = '',
      offerSummary = '',
      focusNotes = '',
      messages = [],
      prompt = '',
      isInCall = false
    } = body;

    const incomingPrompt = String(prompt || '').trim();
    if (!incomingPrompt) {
      return res.status(400).json({ error: 'Missing prompt' });
    }

    const model = process.env.GEMINI_MODEL || 'gemini-3.5-flash-lite';
    const systemText = buildSystemInstruction({ goal, behavior, offerSummary, focusNotes, isInCall });
    const contents = buildContents(messages, incomingPrompt);

    const upstream = await fetch(
      `https://generativelanguage.googleapis.com/v1beta/models/${model}:streamGenerateContent?alt=sse&key=${encodeURIComponent(apiKey)}`,
      {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          systemInstruction: { parts: [{ text: systemText }] },
          contents,
          generationConfig: {
            temperature: 0.7,
            maxOutputTokens: 1024,
            thinkingConfig: { thinkingLevel: 'MINIMAL' }
          }
        })
      }
    );

    if (!upstream.ok || !upstream.body) {
      const errText = await upstream.text();
      return res.status(upstream.status || 502).json({ error: 'upstream_error', detail: errText.slice(0, 300) });
    }

    res.setHeader('Content-Type', 'text/plain; charset=utf-8');
    res.setHeader('Cache-Control', 'no-cache, no-transform');
    res.setHeader('X-Accel-Buffering', 'no');

    const reader = upstream.body.getReader();
    const decoder = new TextDecoder();
    let buffer = '';

    while (true) {
      const { value, done } = await reader.read();
      if (done) break;
      buffer += decoder.decode(value, { stream: true });
      const lines = buffer.split('\n');
      buffer = lines.pop() || '';
      for (const line of lines) {
        const trimmed = line.trim();
        if (!trimmed.startsWith('data:')) continue;
        const jsonStr = trimmed.slice(5).trim();
        if (!jsonStr || jsonStr === '[DONE]') continue;
        try {
          const parsed = JSON.parse(jsonStr);
          const chunk = parsed?.candidates?.[0]?.content?.parts?.[0]?.text;
          if (chunk) {
            res.write(chunk);
          }
        } catch {
          // ignore partial JSON chunks
        }
      }
    }
    res.end();
  } catch (err) {
    if (!res.headersSent) {
      return res.status(500).json({ error: 'coach_error', message: err?.message || 'AI request failed' });
    }
    res.end();
  }
}
