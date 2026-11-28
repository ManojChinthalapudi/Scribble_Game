import { useEffect } from 'react';

export default function ScoringPanel({ rules, onClose }) {
  useEffect(() => {
    const onKey = (event) => {
      if (event.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [onClose]);

  const r = rules || {};
  const guesserMax = (r.guesserBase ?? 40) + (r.guesserSpeedBonus ?? 60);
  const drawerMax = (r.drawerBase ?? 20) + (r.drawerSpeedBonus ?? 60);
  const streakMax = 1 + (r.streakStep ?? 0.2) * (r.streakCap ?? 5);

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal scoring-modal" onClick={(event) => event.stopPropagation()}>
        <button className="modal-close" onClick={onClose} aria-label="Close">×</button>
        <span className="eyebrow">House rules</span>
        <h2>How scoring works</h2>
        <p className="muted">Everything is calculated on the server, so every device sees the same numbers.</p>

        <div className="formula-grid">
          <div className="formula-card">
            <h3>For guessers</h3>
            <p className="formula">(40 + 60 × time left) × streak</p>
            <ul>
              <li>Instant answer: <b>{guesserMax}</b> points. Last second: <b>{r.guesserBase ?? 40}</b>.</li>
              <li>Each correct guess in a row adds <b>{Math.round((r.streakStep ?? 0.2) * 100)}%</b>, capped at <b>×{streakMax.toFixed(1)}</b>.</li>
              <li>A wrong guess costs <b>{Math.abs(r.wrongGuess ?? 15)}</b> and breaks the streak.</li>
            </ul>
          </div>

          <div className="formula-card">
            <h3>For the drawer</h3>
            <p className="formula">(20 + 60 × speed) × guesser bonus</p>
            <ul>
              <li>Fast guesses are proof of a good drawing: up to <b>{drawerMax}</b> points each.</li>
              <li>Every extra correct guesser adds <b>{Math.round((r.drawerCrowdBonus ?? 0.05) * 100)}%</b> to that reward.</li>
              <li>All players guessed? <b>+{r.cleanSweep ?? 100}</b> clean-sweep bonus.</li>
              <li>Skipping a word costs <b>{Math.abs(r.skip ?? 10)}</b> points.</li>
            </ul>
          </div>
        </div>

        <div className="rules-note">
          <b>Streak rule:</b> it carries over between rounds, but a wrong guess — or a round where you
          never guess — resets it to zero.
        </div>

        {(r.notes || []).length > 0 && (
          <details className="raw-notes">
            <summary>Server rule summary</summary>
            <ul>{r.notes.map((note) => <li key={note}>{note}</li>)}</ul>
          </details>
        )}
      </div>
    </div>
  );
}
