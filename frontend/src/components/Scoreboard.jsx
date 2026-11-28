export default function Scoreboard({ players, drawerId, playerId }) {
  const sorted = [...players].sort((a, b) => b.score - a.score || a.name.localeCompare(b.name));

  return (
    <div className="scoreboard card">
      <div className="panel-title">
        Scoreboard
        <span className="muted small">sorted by points</span>
      </div>
      <ul className="score-rows">
        {sorted.map((player, index) => (
          <li
            key={player.id}
            className={`${player.id === playerId ? 'me' : ''} ${player.id === drawerId ? 'drawer' : ''}`}
          >
            <span className={`rank rank-${index + 1}`}>{index + 1}</span>
            <span className="avatar small">{player.name.slice(0, 1).toUpperCase()}</span>
            <span className="score-name">
              {player.name}
              {player.id === drawerId && <small> ✎ drawing</small>}
            </span>
            {player.streak > 1 && (
              <span className="streak" title={`${player.streak} correct in a row`}>🔥{player.streak}</span>
            )}
            {player.roundDelta !== 0 && (
              <span className={player.roundDelta > 0 ? 'delta plus' : 'delta minus'}>
                {player.roundDelta > 0 ? '+' : ''}{player.roundDelta}
              </span>
            )}
            <strong className="score-value">{player.score}</strong>
          </li>
        ))}
      </ul>
    </div>
  );
}
