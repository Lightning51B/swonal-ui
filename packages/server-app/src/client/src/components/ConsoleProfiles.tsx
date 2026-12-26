import React, { useEffect, useRef, useState } from 'react';
import { getContrastTextColor } from '../utils/units';
import type { UserProfile } from '../types';
import type { useSwonalState } from '../hooks/useSwonalState';

type State = ReturnType<typeof useSwonalState>;
type Page = 'wake' | 'switch' | 'manage' | 'edit' | 'create' | 'photo' | 'signin';
const colors = ['#00e7ef','#ec0074','#44d6b0','#ffc54a','#b366fa'];
const photoKey = (id: string) => 'swonal.kiosk.portrait.' + id;

function portrait(id: string) {
  try { return localStorage.getItem(photoKey(id)) ?? ''; } catch { return ''; }
}
export function Avatar({user, src = portrait(user.id)}: {user: Pick<UserProfile,'name'|'id'|'accentColor'>; src?: string}) {
  const color = user.accentColor || colors[0];
  return <span className="console-avatar" aria-hidden="true" style={{backgroundColor:color, borderColor:color, color:getContrastTextColor(color)}}>
    {src ? <img src={src} alt=""/> : user.name.trim().slice(0,1).toUpperCase() || '+'}
  </span>;
}

async function thumbnail(file: File) {
  if (!file.type.startsWith('image/') || file.size > 12 * 1024 * 1024) throw Error();
  const image = new Image();
  image.src = URL.createObjectURL(file);
  try {
    await image.decode();
    const n = Math.min(image.naturalWidth, image.naturalHeight);
    const canvas = document.createElement('canvas');
    canvas.width = canvas.height = 384;
    const ctx = canvas.getContext('2d');
    if (!ctx || !n) throw Error();
    ctx.drawImage(image, (image.naturalWidth-n)/2, (image.naturalHeight-n)/2,n,n,0,0,384,384);
    return canvas.toDataURL('image/jpeg',.86);
  } finally { URL.revokeObjectURL(image.src); }
}

function Clock() {
  const [now,setNow] = useState(() => new Date());
  useEffect(() => {
    const timer = setInterval(() => setNow(new Date()),10000);
    return () => clearInterval(timer);
  },[]);
  return <div className="text-center"><b className="text-5xl italic border-b-8 border-[var(--accent-primary)]">Swonal</b>
    <div className="text-[132px] leading-none font-bold mt-20">{now.toLocaleTimeString(undefined,{hour:'numeric',minute:'2-digit',hour12:true}).replace(/\s*[AP]M/i,'')}</div>
    <div className="text-3xl uppercase tracking-widest mt-3 opacity-75">{now.toLocaleDateString(undefined,{weekday:'long',month:'long',day:'numeric'})}</div></div>;
}

export function ProfilePage({ users, choose, swonal, account, back, allowed }: {
  users: UserProfile[]; choose: (id: string) => void; swonal?: State; account?: boolean; back?: () => void; allowed?: () => boolean;
}) {
  const [page,go] = useState<Page>(account ? 'switch' : 'wake');
  const [userId,setId] = useState('');
  const [name,setName] = useState('');
  const [accent,setAccent] = useState(colors[0]);
  const [photo,setPhoto] = useState('');
  const [draft,setDraft] = useState('');
  const [busy,setBusy] = useState(false);
  const [error,setError] = useState('');
  const mounted = useRef(false);
  const picking = useRef(0);
  useEffect(() => { mounted.current = true; return () => { mounted.current = false; }; },[]);
  const [origin,setOrigin] = useState<Page>('wake');
  const [from,setFrom] = useState<Page>('wake');
  const edit = (user?: UserProfile) => {
    setOrigin(page); setId(user?.id ?? ''); setName(user?.name ?? ''); setAccent(user?.accentColor ?? colors[0]);
    setPhoto(user ? portrait(user.id) : ''); setError(''); go(user ? 'edit' : 'create');
  };
  function previous() {
    picking.current++; setError('');
    if (page === 'switch') back?.();
    else if (page === 'photo') go(userId ? 'edit' : 'create');
    else if (page === 'edit' || page === 'create') go(origin);
    else go(from);
  }
  async function save() {
    if (!swonal || !name.trim() || busy || !allowed?.()) return;
    setBusy(true); setError('');
    try {
      const result: {profile?: UserProfile} = {};
      const receive = (profile: UserProfile) => { result.profile = profile; };
      if (userId) await swonal.updateUserPreferences(userId, {name:name.trim(), accentColor:accent, avatarColor:accent}, receive);
      else await swonal.createUser(name.trim(),accent,swonal.activeUnit,receive);
      const saved = result.profile;
      if (!mounted.current || !allowed()) return;
      if (!saved) { setError('Could not save this profile. Check the connection and try again.'); return; }
      setId(saved.id);
      try {
        if (photo) localStorage.setItem(photoKey(saved.id),photo);
        else if (portrait(saved.id)) localStorage.removeItem(photoKey(saved.id));
      } catch { setError('Profile saved. This browser could not store the photo.'); go('edit'); return; }
      if (userId) go('manage'); else choose(saved.id);
    } catch { if (mounted.current) setError('Save not confirmed. Check the household list before retrying.'); }
    finally { if (mounted.current) setBusy(false); }
  }
  const wake = page === 'wake';
  const title = {wake:'Who’s training?', switch:'Switch profile', manage:'Manage profiles', signin:'Sign in', edit:'Edit profile',create:'Create profile',photo:'Profile photo'}[page];
  const draftUser = {id:userId,name,accentColor:accent};
  const add = <button className="console-add" onClick={() => edit()}><span>＋</span>Add profile</button>;
  return <section className="console-page">
    {wake ? <Clock/> : <header><button onClick={previous} disabled={busy} aria-label="Back">‹</button>{title}<span/></header>}
    {wake || page === 'switch' ? <>
      <h1 className="text-center" style={{marginTop:wake && users.length<=2 ? 104 : 40}}>{title}</h1>
      {!wake && <p>Select who is training. Each profile keeps its own history.</p>}
      <div className="profile-grid" data-columns={users.length > 4 ? 3 : 2}>
        {users.map(user => <button key={user.id} onClick={() => choose(user.id)}><Avatar user={user}/>{user.name}</button>)}
        {users.length > 4 && add}
      </div>
      {users.length <= 4 && add}
      <div className={wake ? "flex justify-center gap-16 mt-20" : "grid gap-5 mt-8 [&_button]:min-h-24 [&_button]:rounded-2xl [&_button]:bg-[var(--bg-surface-solid)]"}>
        <button onClick={() => {setFrom(page);go('manage');}}>Manage profiles</button>
        {wake ? <button className="text-[var(--accent-ink)]" onClick={() => {setFrom(page);go('signin');}}>Sign in</button>
          : <button onClick={() => go('wake')}>Return to selector</button>}
      </div>
    </> : page === 'manage' || page === 'signin' ? <>
      <h1>{page === 'manage' ? title : 'Welcome back'}</h1>
      <p>{page === 'manage' ? 'Choose a profile to edit its name, photo or color.' : 'This gym is unlocked. Choose your household profile to continue.'}</p>
      {users.map(user => <button className="console-row" key={user.id} onClick={() => page === 'manage' ? edit(user) : choose(user.id)}>
        <Avatar user={user}/><span>{user.name}<small>{page === 'manage' ? 'Edit profile · Change photo' : 'Sign in'}</small></span>›</button>)}
      <button className="console-action" onClick={() => edit()}>＋ Add profile</button>
    </> : page === 'photo' ? <>
      <h1>Choose your photo</h1><p>Stored in this browser for this profile only.</p>
      <Avatar user={draftUser} src={draft}/>
      <label className="console-row cursor-pointer">Choose an existing photo<input className="sr-only" type="file" accept="image/*" onChange={async e => {
        const file = e.target.files?.[0]; if (!file) return;
        const request = ++picking.current;
        try { const src = await thumbnail(file); if (mounted.current && request === picking.current) {setDraft(src);setError('');} }
        catch { if (mounted.current && request === picking.current) setError('Choose a readable image up to 12 MB.'); }
      }}/></label>
      <button className="console-row" onClick={() => {picking.current++;setDraft('');setError('');}}>Use initials instead</button>
      <button className="console-action" onClick={() => {setPhoto(draft);previous();}}>Save photo</button>
    </> : <>
      <h1>{userId ? 'Edit profile' : 'Make it yours'}</h1><p>A profile keeps your settings and training history separate.</p>
      <button disabled={busy} className="block mx-auto text-[var(--accent-ink)]" onClick={() => {setDraft(photo);go('photo');}}><Avatar user={draftUser} src={photo}/>Change photo</button>
      <label>Display name<input className="console-row" value={name} maxLength={40} disabled={busy} onChange={e=>setName(e.target.value)}/></label>
      <h2>Accent color</h2><div className="flex gap-12">{colors.map(c=><button key={c} aria-label={'Color '+c} aria-pressed={accent===c}
        style={{background:c}} className="size-20 rounded-full aria-pressed:ring-4 ring-offset-4 ring-offset-black ring-white" onClick={()=>setAccent(c)}/>)}</div>
      <button className="console-action" disabled={!name.trim() || busy} onClick={save}>{busy ? 'Saving…' : userId ? 'Save changes' : 'Create profile'}</button>
    </>}
    {error && <p role="alert">{error}</p>}
  </section>;
}
