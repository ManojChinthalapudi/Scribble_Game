import Chat from './Chat.jsx';
import DrawingCanvas from './DrawingCanvas.jsx';
import Scoreboard from './Scoreboard.jsx';

function letterCount(masked) {
  if (!masked) return 0;
  return (masked.match(/_/g) || []).length;
}

export default function Game({ state, send, messages, drawListener, playerId, inviteUrl, onShare }) {
  const me = state.players.find((player) => player.id === playerId);
  const drawer = state.players.find((player) => player.id === state.drawerId);
  const isDrawer = state.drawerId === playerId;
  const isHost = state.hostId === playerId;
  const drawing = state.phase === 'DRAWING';
  const canGuess = drawing && !isDrawer && !me?.guessed;
  const timerPercent = drawing
    ? Math.max(0, Math.min(100, (state.secondsLeft / (state.roundSeconds || 75)) * 100))
    : 0;
  const hiddenLetters = drawing ? letterCount(state.masked) : 0;
  const winner = state.players.find((player) => player.id === state.winnerId);

  return (
    <div className="game-layout">
      <section className="stage">
        <div className="stage-top">
          <div className="stage-meta">
            <span className="round-pill">Round {state.round} / {state.totalRounds}</span>
            <span className="drawer-pill">
              {isDrawer ? 'You are drawing' : `${drawer?.name || 'Someone'} is drawing`}
            </span>
          </div>

          <div className={`timer ${state.secondsLeft <= 10 && drawing ? 'urgent' : ''}`}>
            <div className="timer-bar"><span style={{ width: `${timerPercent}%` }} /></div>
            <strong>{drawing || state.phase === 'ROUND_END' ? `${state.secondsLeft}s` : '—'}</strong>
          </div>

          {drawing && (
            <div className={`word-box ${isDrawer ? 'secret' : ''}`}>
              {isDrawer ? (
                <>
                  <small>Your word — don't say it out loud!</small>
                  <strong>{state.word}</strong>
                </>
              ) : (
                <>
                  <small>Guess the word · {hiddenLetters} letters</small>
                  <strong className="masked">{state.masked}</strong>
                </>
              )}
            </div>
          )}

          <div className="stage-actions">
            {isDrawer && drawing && (
              <button className="ghost-button" onClick={() => send('skip')} disabled={state.skipsLeft <= 0}>
                Skip word ({state.skipsLeft})
              </button>
            )}
            <button
              className="ghost-button"
              onClick={() => navigator.clipboard?.writeText(inviteUrl)}
              title="Copy invite link"
            >
              Copy link ⧉
            </button>
            <button className="whatsapp-button" onClick={onShare} title="Share invite on WhatsApp">
              WhatsApp ↗
            </button>
          </div>
        </div>

        <DrawingCanvas
          canDraw={isDrawer && drawing}
          drawListener={drawListener}
          send={send}
          resetKey={`${state.roomCode}-${state.round}`}
        />

        {drawing && !isDrawer && (
          <div className="guess-reminder">
            {me?.guessed
              ? '✅ Correct! Cheer on the others while they guess.'
              : 'Type your guess in the chat on the right. Faster answers earn more.'}
          </div>
        )}

        {state.phase === 'ROUND_END' && (
          <div className="overlay">
            <div className="overlay-card card">
              <span className="eyebrow">Round {state.round} complete</span>
              <h2>The word was <em>{state.word}</em></h2>
              <ul className="result-list">
                {[...(state.results || [])]
                  .sort((a, b) => b.points - a.points)
                  .map((result) => (
                    <li key={result.playerId}>
                      <span className="avatar small">{result.name.slice(0, 1).toUpperCase()}</span>
                      <span className="result-name">{result.name}</span>
                      <span className={result.guessed ? 'result-ok' : 'result-miss'}>
                        {result.guessed ? 'guessed ✓' : 'missed'}
                      </span>
                      <strong className={result.points >= 0 ? 'plus' : 'minus'}>
                        {result.points > 0 ? '+' : ''}{result.points}
                      </strong>
                    </li>
                  ))}
              </ul>
              {isHost ? (
                <button className="primary-button" onClick={() => send('next')}>Next round →</button>
              ) : (
                <p className="muted">The host starts the next round…</p>
              )}
            </div>
          </div>
        )}

        {state.phase === 'GAME_END' && (
          <div className="overlay">
            <div className="overlay-card card center">
              <span className="eyebrow">Game over</span>
              <h2>🏆 {winner?.name || 'Nobody'} wins!</h2>
              <p className="big-score">{winner?.score ?? 0} points</p>
              <ul className="final-list">
                {[...state.players]
                  .sort((a, b) => b.score - a.score)
                  .map((player, index) => (
                    <li key={player.id}>
                      <span>{index + 1}. {player.name}</span>
                      <strong>{player.score}</strong>
                    </li>
                  ))}
              </ul>
              {isHost ? (
                <button className="primary-button" onClick={() => send('next')}>Play again →</button>
              ) : (
                <p className="muted">Waiting for the host to play again…</p>
              )}
            </div>
          </div>
        )}
      </section>

      <aside className="side">
        <Scoreboard players={state.players} drawerId={state.drawerId} playerId={playerId} />
        <Chat
          messages={messages}
          players={state.players}
          canGuess={canGuess}
          guessed={!!me?.guessed}
          isDrawer={isDrawer}
          phase={state.phase}
          send={send}
        />
      </aside>
    </div>
  );
}
