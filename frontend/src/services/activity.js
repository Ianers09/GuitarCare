import { Droplets, Hammer, Music2, Ruler, SlidersHorizontal, Wrench } from "lucide-react";

// One color + icon per kind of work, used everywhere work is shown so it can be scanned at a glance.
export const ACTIVITY_META = {
  "String replacement": { icon: Music2, tone: "strings" },
  Cleaning: { icon: Droplets, tone: "clean" },
  "Fretboard maintenance": { icon: Ruler, tone: "fret" },
  Setup: { icon: SlidersHorizontal, tone: "setup" },
  Repair: { icon: Hammer, tone: "repair" },
  Other: { icon: Wrench, tone: "other" },
};

export function activityMeta(type) {
  return ACTIVITY_META[type] || ACTIVITY_META.Other;
}

export const TYPE_TONE = { Electric: "electric", Acoustic: "acoustic", Classical: "classical", Bass: "bass", Other: "other" };
