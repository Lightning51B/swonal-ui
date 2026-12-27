export function ConsoleLoading({status, inline = false}: {status: string; inline?: boolean}) {
  const size = inline ? 40 : 144;
  const stroke = inline ? 3 : 7;
  const radius = (size - stroke) / 2;
  return <span role="status" className={inline ? 'console-loading-inline' : 'console-loading-page'}>
    <svg className="console-loading-ring" aria-hidden="true" width={size} height={size} fill="none" strokeWidth={stroke}>
      <circle cx="50%" cy="50%" r={radius} stroke="#202C3D"/>
      <circle cx="50%" cy="50%" r={radius} stroke="var(--accent-primary)" strokeLinecap="round"
        strokeDasharray={Math.PI * radius / 2 + ' ' + Math.PI * radius * 1.5}/>
    </svg>
    {status}
  </span>;
}
