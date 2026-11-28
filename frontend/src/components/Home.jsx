export default function Home({ name, setName, roomInput, setRoomInput, onCreate, onJoin, scoring, onShowScoring }) {
  const create = (event) => {
    event.preventDefault();
    onCreate(name.trim() || 'Player');
  };

  const join = (event) => {
    event.preventDefault();
    const linkMatch = roomInput.match(/[?&]room=([A-Za-z0-9]+)/i);
    const code = linkMatch ? linkMatch[1] : roomInput.replace(/[^A-Za-z0-9]/g, '');
    if (code.length !== 5) return;
    onJoin(code, name.trim() || 'Player');
  };

  const guesserMax = scoring ? scoring.guesserBase + scoring.guesserSpeedBonus : 100;
  const drawerMax = scoring ? scoring.drawerBase + scoring.drawerSpeedBonus : 80;

  return (
    <div className="home">
      <section className="hero">
        <div className="hero-copy">
          <span className="eyebrow">A drawing game for your group</span>
          <h1>Get the words.<br /><em>Break the scoreboard.</em></h1>
          <p>
            One player draws, everyone else races to guess. But here, quick guesses pay the
            drawer too — and a hot streak is worth far more than a single lucky answer.
          </p>
          <button className="text-link" onClick={onShowScoring}>See the scoring rules →</button>
        </div>
        <div className="hero-art" aria-hidden="true">
          <div className="doodle doodle-one">✏️</div>
          <div className="doodle doodle-two">🎨</div>
          <div className="doodle doodle-three">💡</div>
        </div>
      </section>

      <section className="home-cards">
        <form className="card" onSubmit={create}>
          <div className="card-icon">＋</div>
          <h2>Start a room</h2>
          <p className="muted">You become the host. Share the link with friends.</p>
          <label className="field">
            <span>Your nickname</span>
            <input
              value={name}
              maxLength={18}
              placeholder="e.g. Alex"
              onChange={(event) => setName(event.target.value)}
              autoComplete="nickname"
            />
          </label>
          <button className="primary-button" type="submit">Create room</button>
        </form>

        <form className="card" onSubmit={join}>
          <div className="card-icon">↗</div>
          <h2>Join friends</h2>
          <p className="muted">Enter a 5-letter code or paste the invite link.</p>
          <label className="field">
            <span>Nickname</span>
            <input
              value={name}
              maxLength={18}
              placeholder="e.g. Sam"
              onChange={(event) => setName(event.target.value)}
              autoComplete="nickname"
            />
          </label>
          <label className="field">
            <span>Room code</span>
            <input
              value={roomInput}
              placeholder="ABCDE"
              maxLength={80}
              onChange={(event) => setRoomInput(event.target.value)}
              spellCheck="false"
            />
          </label>
          <button className="primary-button secondary" type="submit" disabled={roomInput.replace(/[^A-Za-z0-9]/g, '').length !== 5}>
            Join room
          </button>
        </form>
      </section>

      <section className="score-preview">
        <div>
          <span className="score-number">{guesserMax}</span>
          <span className="score-label">max for a fast guess</span>
        </div>
        <div>
          <span className="score-number">×2</span>
          <span className="score-label">top streak multiplier</span>
        </div>
        <div>
          <span className="score-number">{drawerMax}</span>
          <span className="score-label">drawer points per quick guess</span>
        </div>
        <div>
          <span className="score-number">+{scoring?.cleanSweep ?? 100}</span>
          <span className="score-label">clean-sweep bonus</span>
        </div>
      </section>
    </div>
  );
}
