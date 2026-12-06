interface Props {
  title: string;
  subtitle: string;
  eyebrow?: string;
}

export default function PageHeader({ title, subtitle, eyebrow }: Props) {
  return (
    <div>
      {eyebrow && <p className="mb-2 text-xs font-bold uppercase tracking-[0.2em] text-coral">{eyebrow}</p>}
      <h1 className="font-display text-3xl font-bold tracking-tight text-ink sm:text-4xl">{title}</h1>
      <p className="mt-2 text-ink/55">{subtitle}</p>
    </div>
  );
}
