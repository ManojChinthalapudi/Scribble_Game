import { useEffect, useState } from 'react';

const ROUND_OPTIONS = [5, 8, 12, 16];
const TIME_OPTIONS = [60, 75, 90, 120];
const SKIP_OPTIONS = [0, 1, 2, 3];

export default function Lobby({ state, send, playerId, inviteUrl, onCopy, onShare }) {
  const [settings, setSettings] = useState(state.settings);
  const isHost = state.hostId === playerId;

  useEffect(() => {
    setSettings(state.settings);
  }, [state.settings?.rounds, state.settings?.seconds, state.settings?.skips]);

  const change = (key, value) => {
    const next = { ...settings, [key]: Number(value) };
    setSettings(next);
    send('settings', next);
  };

  return (
    <div className="lobby">
      <section className="lobby-main card">
        <div className="room-banner">
          <div>
            <span className="eyebrow">Your room code</span>
            <h1 className="room-code">{state.roomCode}</h1>
          </div>
          <div className="room-banner-actions">
            <div className="share-buttons">
              <button className="ghost-button" onClick={onCopy}>Copy link ⧉</button>
              <button className="whatsapp-button" onClick={onShare}>Share on WhatsApp ↗</button>
            </div>
            <p className="muted small">
              Same Wi‑Fi? This link works directly. Friends on mobile data? Run <code>share-online.cmd</code>,
              open the public URL it prints, then share from here.
            </p>
          </div>
        </div>

        <div className="divider" />

        <div className="lobby-section-head">
          <h2>Players <span className="count-pill">{state.players.length}</span></h2>
          {isHost && <span className="muted small">You are the host</span>}
        </div>

        <ul className="player-list">
          {state.players.map((player) => (
            <li key={player.id} className={player.id === playerId ? 'me' : ''}>
              <span className="avatar">{player.name.slice(0, 1).toUpperCase()}</span>
              <span className="player-name">
                {player.name}
                {player.id === playerId && <small> (you)</small>}
              </span>
              {player.host && <span className="badge gold" title="Host">★</span>}
              {!player.connected && <span className="badge">away</span>}
            </li>
          ))}
        </ul>

        {isHost ? (
          <div className="settings-block">
            <h2>Room settings</h2>
            <div className="settings-grid">
              <label className="field">
                <span>Rounds</span>
                <select value={settings.rounds} onChange={(event) => change('rounds', event.target.value)}>
                  {ROUND_OPTIONS.map((value) => <option key={value} value={value}>{value} rounds</option>)}
                </select>
              </label>
              <label className="field">
                <span>Time per round</span>
                <select value={settings.seconds} onChange={(event) => change('seconds', event.target.value)}>
                  {TIME_OPTIONS.map((value) => <option key={value} value={value}>{value} seconds</option>)}
                </select>
              </label>
              <label className="field">
                <span>Drawer skips</span>
                <select value={settings.skips} onChange={(event) => change('skips', event.target.value)}>
                  {SKIP_OPTIONS.map((value) => <option key={value} value={value}>{value} per round</option>)}
                </select>
              </label>
            </div>
            <button className="primary-button big" onClick={() => send('start')}>
              Start game →
            </button>
            <p className="muted small center">Need at least 2 connected players.</p>
          </div>
        ) : (
          <div className="waiting">
            <div className="spinner" />
            Waiting for the host to start the game…
          </div>
        )}
      </section>

      <aside className="lobby-aside card">
        <h2>How this game scores</h2>
        <ul className="rule-list">
          <li><b>Guess fast.</b> A correct answer starts at 100 points and slides down to 40.</li>
          <li><b>Build a streak.</b> Each correct guess in a row adds 20%, up to double points.</li>
          <li><b>Reward the drawer.</b> Quick guesses earn the drawer more — up to 80 per guess.</li>
          <li><b>Clean sweep.</b> Get everyone to guess in one round: +100 for the drawer.</li>
          <li><b>Mistakes cost.</b> Wrong guesses cost 15; skipping a word costs the drawer 10.</li>
        </ul>
        <p className="muted small">A wrong guess breaks your streak. So does a round where you never guess.</p>
      </aside>
    </div>
  );
}
