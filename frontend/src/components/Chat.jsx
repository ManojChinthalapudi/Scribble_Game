import { useEffect, useRef, useState } from 'react';

function nameFor(players, playerId, fallback) {
  return players.find((player) => player.id === playerId)?.name || fallback || 'Someone';
}

function Message({ message, players }) {
  if (message.kind === 'correct') return null; // shown via the richer 'correct' event

  if (message.kind === 'system') {
    return <div className="chat-system">{message.text}</div>;
  }

  if (message.kind === 'correctSummary') {
    return (
      <div className="chat-correct">
        <b>{nameFor(players, message.guesserId)}</b> guessed it!
        <span className="plus">+{message.guesserPoints}</span>
        <small>
          streak ×{message.streak} · drawer +{message.drawerPoints}
        </small>
      </div>
    );
  }

  if (message.kind === 'penalty') {
    return (
      <div className="chat-penalty">
        {nameFor(players, message.playerId)} <span>{message.points}</span>
      </div>
    );
  }

  return (
    <div className="chat-line">
      <b>{message.name}:</b> {message.text}
    </div>
  );
}

export default function Chat({ messages, players, canGuess, guessed, isDrawer, phase, send }) {
  const [draft, setDraft] = useState('');
  const endRef = useRef(null);

  useEffect(() => {
    endRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' });
  }, [messages.length]);

  const submit = (event) => {
    event.preventDefault();
    const text = draft.trim();
    if (!text || !canGuess) return;
    send('guess', { text });
    setDraft('');
  };

  let placeholder = 'Type your guess…';
  if (phase !== 'DRAWING') placeholder = 'Waiting for the next round…';
  else if (isDrawer) placeholder = 'You are drawing — watch the guesses';
  else if (guessed) placeholder = 'Correct! Waiting for the others…';

  return (
    <div className="chat card">
      <div className="panel-title">Chat &amp; guesses</div>
      <div className="chat-messages">
        {messages.length === 0 && <div className="chat-empty">No messages yet. Say hi!</div>}
        {messages.map((message, index) => (
          <Message key={index} message={message} players={players} />
        ))}
        <div ref={endRef} />
      </div>
      <form className="chat-input" onSubmit={submit}>
        <input
          value={draft}
          onChange={(event) => setDraft(event.target.value)}
          placeholder={placeholder}
          disabled={!canGuess}
          maxLength={120}
          autoComplete="off"
        />
        <button type="submit" disabled={!canGuess || !draft.trim()}>Send</button>
      </form>
    </div>
  );
}
