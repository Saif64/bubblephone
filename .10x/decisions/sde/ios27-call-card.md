# SDE: iOS 27 call card and exact layout (1.4.1)

- `Spot` places items by share of the screen; `KeySize` sizes the round keys from the screen width.
- `StandingPerson` / `LargePhoto` draw the person up to 90% of the width (at most 1.6x), fading at the card's foot.
- `callFacts` (pure, unit tested) picks delivery, wanted to say, birthday within a week, last note, last call;
  `factCards` words them; `InfoCard` draws them with a pager; its round button opens the notes.
- `CallIcons`: filled Material icons (Apache 2.0) for call surfaces only; keypad dots drawn as a 3 x 3 grid.
- Contact birthday read with the lookup (one query, cached with the contact).
