#!/usr/bin/env python3
"""Independent conduit bending calculator, written only from PRD.md section 4.

Usage: python generate_cross_check.py OUTPUT_PATH
"""

import math
import random
import re
import sys
from collections import Counter
from fractions import Fraction as F
from pathlib import Path

PRD = Path(__file__).resolve().parent.parent / "PRD.md"
SEED = 20261225
LIMIT = F(240)
KINDS_NO_METHOD = ("STUB", "BACK", "TIGHT")
SIXTEENTH = F(1, 16)

ANGLES = ["10", "22.5", "30", "45", "60"]
RETURN_ANGLE = {"45": "22.5", "60": "30"}

FIELD_OFFSET = {  # angle: (multiplier, shrink per inch)
    "10": (F(6), F(1, 16)),
    "22.5": (F(26, 10), F(3, 16)),
    "30": (F(2), F(1, 4)),
    "45": (F(14, 10), F(3, 8)),
    "60": (F(12, 10), F(1, 2)),
}
FIELD_SADDLE = {  # center angle: (spacing per inch, shrink per inch)
    "45": (F(5, 2), F(3, 16)),
    "60": (F(2), F(1, 4)),
}
PRD_EXACT = {  # angle: (multiplier, shrink per inch), as printed
    "10": ("5.7588", "0.0875"),
    "22.5": ("2.6131", "0.1989"),
    "30": ("2.0000", "0.2679"),
    "45": ("1.4142", "0.4142"),
    "60": ("1.1547", "0.5774"),
}
WARN_UNDER = {"22.5": F(2), "30": F(3), "45": F(5), "60": F(6)}


def derive_exact():
    table = {}
    for angle in ANGLES:
        rad = math.radians(float(angle))
        mult = f"{1 / math.sin(rad):.4f}"
        shrink = f"{math.tan(rad / 2):.4f}"
        assert (mult, shrink) == PRD_EXACT[angle], (angle, mult, shrink)
        table[angle] = (F(mult), F(shrink))
    return table


EXACT_OFFSET = derive_exact()


def true_depth(rise, roll):
    """sqrt(rise^2 + roll^2) to the nearest 1/10000, exact half up, integers only."""
    square = (rise * rise + roll * roll) * 10 ** 8
    four = 4 * square.numerator // square.denominator
    return F((math.isqrt(four) + 1) // 2, 10000)


def offset_pair(method, distance, depth, angle):
    mult, shrink = (EXACT_OFFSET if method == "EXACT" else FIELD_OFFSET)[angle]
    far = distance + depth * shrink
    return [far - depth * mult, far]


def raw_marks(kind, method, args, angle):
    """Unrounded marks, in pipe order."""
    if kind in ("STUB", "TIGHT"):
        return [args[0] - args[1]]
    if kind == "BACK":
        return [args[0]]
    if kind == "OFFSET":
        return offset_pair(method, args[0], args[1], angle)
    if kind == "ROLLING":
        return offset_pair(method, args[0], true_depth(args[1], args[2]), angle)
    if kind == "KICK":
        mult = (EXACT_OFFSET if method == "EXACT" else FIELD_OFFSET)[angle][0]
        return [args[0] * mult]
    if kind == "FOURSADDLE":
        distance, width, depth = args
        first, second = offset_pair(method, distance, depth, angle)
        third = second + width
        return [first, second, third, third + (second - first)]
    assert kind == "SADDLE", kind
    if method == "EXACT":
        spacing, shrink = EXACT_OFFSET[RETURN_ANGLE[angle]]
    else:
        spacing, shrink = FIELD_SADDLE[angle]
    center = args[0] + args[1] * shrink
    return [center - args[1] * spacing, center, center + args[1] * spacing]


def round_sixteenths(value):
    return math.floor(value * 16 + F(1, 2))


END_KINDS = ("STUB", "OFFSET", "ROLLING", "SADDLE", "FOURSADDLE")
CODES = ("CLOSE", "END", "LONG")


def marks_too_close(kind, method, args, angle):
    if kind == "SADDLE":
        return args[1] < 1
    if kind == "OFFSET":
        depth = args[1]
    elif kind == "ROLLING":
        depth = true_depth(args[1], args[2])
    elif kind == "FOURSADDLE":
        depth = args[2]
        if args[1] < 5:
            return True
    else:
        return False
    mult = (EXACT_OFFSET if method == "EXACT" else FIELD_OFFSET)[angle][0]
    return depth * mult < 5 or (angle in WARN_UNDER and depth < WARN_UNDER[angle])


def warnings(kind, method, args, angle, raw):
    """Codes in the fixed order, judged on unrounded values."""
    found = (marks_too_close(kind, method, args, angle),
             kind in END_KINDS and min(raw) < 2,
             max(raw) > 120)
    return "".join(";" + code for code, hit in zip(CODES, found) if hit)


def solve(kind, method, args, angle):
    if any(x <= 0 or x > LIMIT for x in args):
        return "ERROR"
    raw = raw_marks(kind, method, args, angle)
    rounded = [round_sixteenths(m) for m in raw]
    if any(m <= 0 for m in raw) or any(r <= 0 for r in rounded):
        return "ERROR"
    if len(set(rounded)) != len(rounded):
        return "ERROR"
    out = ",".join(str(r) for r in sorted(rounded))
    return out + warnings(kind, method, args, angle, raw)


# ---------------------------------------------------------------- self-test

FIELDS = {
    "STUB": ("height", "take-up"),
    "BACK": ("distance",),
    "TIGHT": ("distance", "take-up"),
    "OFFSET": ("distance", "depth"),
    "SADDLE": ("distance", "depth"),
    "ROLLING": ("distance", "rise", "roll"),
    "KICK": ("depth",),
    "FOURSADDLE": ("distance", "width", "depth"),
}


def parse_inches(text):
    text = text.strip()
    whole, dash, frac = text.partition("-")
    return F(whole) + F(frac) if dash else F(text)


def self_test():
    rows = []
    for line in PRD.read_text(encoding="utf-8").splitlines():
        cells = [x.strip() for x in line.strip().strip("|").split("|")]
        if len(cells) == 4 and re.fullmatch(r"[SBORKQT]\d+( K)?", cells[0]):
            rows.append(cells)
    assert len(rows) == 30, f"expected 30 PRD examples, found {len(rows)}"
    failures = []
    for ident, bend, inputs, marks in rows:
        kind = bend.upper()
        values = dict(re.findall(
            r"(height|take-up|distance|depth|angle|rise|roll|width) ([\d.]+)", inputs))
        args = tuple(F(values[name]) for name in FIELDS[kind])
        method = "EXACT" if inputs.startswith("exact") else "FIELD"
        if kind in KINDS_NO_METHOD:
            method = "-"
        got = solve(kind, method, args, values.get("angle", "-"))
        if marks == "error":
            want = "ERROR"
        else:
            parts = [p.strip() for p in marks.split(",")]
            warn = parts[-1] == "warning"
            if warn:
                parts.pop()
            want = ",".join(str(int(parse_inches(p) * 16)) for p in parts)
            got, _, codes = got.partition(";")
            if bool(codes) != warn:
                got += ";warning mismatch " + codes
        if got != want:
            failures.append(f"{ident}: want {want}, got {got}")
    assert not failures, "\n".join(failures)
    print(f"self-test: {len(rows)}/30 PRD examples pass")


# --------------------------------------------------------------- generation

rng = random.Random(SEED)
DENOMINATOR = 8000


def allowed(x):
    return DENOMINATOR % x.denominator == 0


def value(low, high):
    den = rng.choice([16, 32, 64, 10, 100, 1000])
    return F(rng.randint(math.ceil(low * den), math.floor(high * den)), den)


def frac(x):
    return f"{x.numerator}/{x.denominator}"


class Cases:
    def __init__(self):
        self.lines = {}

    def add(self, kind, method, args, angle="-"):
        args = tuple(F(x) for x in args)
        assert all(allowed(x) for x in args), (kind, args)
        key = (kind, method, args, angle)
        if key in self.lines:
            return False
        fields = [frac(x) for x in args] + ([] if angle == "-" else [angle])
        self.lines[key] = f"{kind}|{method}|{';'.join(fields)}|{solve(*key)}"
        return True

    def count(self, kind=None, error=None):
        return sum(
            1 for k, v in self.lines.items()
            if (kind is None or k[0] == kind)
            and (error is None or v.endswith("|ERROR") == error)
        )


def variants():
    out = [(k, "-", "-") for k in KINDS_NO_METHOD]
    for kind in ("OFFSET", "ROLLING", "KICK", "FOURSADDLE"):
        out += [(kind, m, c) for m in ("EXACT", "FIELD") for c in ANGLES]
    out += [("SADDLE", m, c) for m in ("EXACT", "FIELD") for c in ("45", "60")]
    return out


def pythagorean(low=1, high=60):
    """(rise, roll) whose squares sum to a perfect square."""
    a, b, c = rng.choice([(3, 4, 5), (5, 12, 13), (8, 15, 17), (7, 24, 25)])
    scale = F(rng.randint(8 * low, 8 * high), 8 * c)
    scale = F(math.floor(scale * 8), 8) or F(1, 8)
    pair = [a * scale, b * scale]
    rng.shuffle(pair)
    return tuple(pair)


def depth_args(kind, depth_low, depth_high):
    """The inputs after distance for a distance-based kind."""
    if kind == "ROLLING":
        if rng.random() < 0.5:
            return pythagorean(max(1, math.floor(depth_low)), max(2, math.floor(depth_high)))
        return (value(depth_low * F(7, 10), depth_high * F(7, 10)),
                value(depth_low * F(7, 10), depth_high * F(7, 10)))
    if kind == "FOURSADDLE":
        return (value(F(1, 2), 30), value(depth_low, depth_high))
    return (value(depth_low, depth_high),)


def add_halves(cases, kind, method, angle, wanted):
    """Cases where a mark is exactly k + 1/2 sixteenths."""
    added = 0
    for _ in range(4000):
        if added == wanted:
            return
        target = F(2 * rng.randint(100, 2400) + 1, 32)
        if kind == "BACK":
            args = (target,)
        elif kind in ("STUB", "TIGHT"):
            takeup = value(1, 12)
            args = (target + takeup, takeup)
        elif kind == "KICK":
            mult = raw_marks(kind, method, (F(1),), angle)[0]
            args = (target / mult,)
        else:
            nice = rng.choice([F(rng.randint(1, 96), 8), F(5 * rng.randint(1, 12), 4),
                               F(625, 8), F(625, 16)])
            if kind == "ROLLING":
                rest = (nice * F(3, 5), nice * F(4, 5))
            elif kind == "FOURSADDLE":
                rest = (value(F(1, 2), 30), nice)
            else:
                rest = (nice,)
            if not all(allowed(x) for x in rest):
                continue
            anchor = raw_marks(kind, method, (F(0),) + rest, angle)[1]
            args = (target - anchor,) + rest
        if all(allowed(x) and 0 < x <= LIMIT for x in args) and solve(kind, method, args, angle) != "ERROR":
            added += cases.add(kind, method, args, angle)


def add_tiny(cases, kind, method, angle):
    """Smallest mark around the round-to-zero boundary of 1/32 inch."""
    if kind == "BACK":
        for x in (F(1, 64), F(31, 1000), F(1, 32), F(32, 1000), F(1, 16)):
            cases.add(kind, method, (x,))
        return
    if kind == "KICK":
        mult = raw_marks(kind, method, (F(1),), angle)[0]
        edge = math.floor(F(1, 32) / mult * DENOMINATOR)
        for n in (1, edge, edge + 1):
            if n > 0:
                cases.add(kind, method, (F(n, DENOMINATOR),), angle)
        return
    if kind in ("STUB", "TIGHT"):
        rest = (value(1, 6),)
        smallest = -rest[0]
    else:
        rest = depth_args(kind, F(1), F(6))
        smallest = raw_marks(kind, method, (F(0),) + rest, angle)[0]
    for target in (F(1, 64), F(1, 32), F(3, 64)):
        a = F(math.ceil((target - smallest) * DENOMINATOR), DENOMINATOR)
        if 0 < a <= LIMIT:
            cases.add(kind, method, (a,) + rest, angle)


def add_coinciding(cases):
    """Marks that do, and only just do not, round to the same sixteenth."""
    small = [F(1, 8000), F(1, 1000), F(1, 64), F(1, 32), F(3, 64), F(1, 16), F(1, 8)]
    for kind, method, angle in variants():
        distance = value(20, 200)
        if kind == "OFFSET":
            for depth in rng.sample(small, 3):
                cases.add(kind, method, (distance, depth), angle)
        elif kind == "SADDLE":
            for height in rng.sample(small, 3):
                cases.add(kind, method, (distance, height), angle)
        elif kind == "ROLLING":
            for leg in rng.sample(small, 2):
                cases.add(kind, method, (distance, leg, leg), angle)
        elif kind == "FOURSADDLE":
            depth = value(6, 10)
            for width in rng.sample(small[:5], 2):
                cases.add(kind, method, (distance, width, depth), angle)
            cases.add(kind, method, (distance, F(10), rng.choice(small[:4])), angle)


def add_boundaries(cases):
    over = (LIMIT + F(1, 64), F(240001, 1000))
    for kind, method, angle in variants():
        size = len(FIELDS[kind])
        base = (value(50, 100),) + tuple(value(2, 8) for _ in range(size - 1))
        # every input position at the limit, above it, or at zero
        for i in range(size):
            for x in (LIMIT, rng.choice(over), F(0)):
                if kind == "BACK" or rng.random() < 0.25:
                    cases.add(kind, method, base[:i] + (x,) + base[i + 1:], angle)
    # rolling true depth above 240 with both inputs inside the limit
    for method in ("EXACT", "FIELD"):
        for angle in ANGLES:
            cases.add("ROLLING", method, (F(240), F(200), F(200)), angle)
    for kind in ("STUB", "TIGHT"):
        for takeup in (5, 6, 8, 11):
            cases.add(kind, "-", (takeup, takeup))
            cases.add(kind, "-", (takeup + F(1, 16), takeup))


def add_warnings(cases):
    step = F(1, 1000)
    for method in ("EXACT", "FIELD"):
        for angle, limit in WARN_UNDER.items():
            for depth in (limit, limit - F(1, 64), limit + F(1, 64), limit - step, limit + step):
                cases.add("OFFSET", method, (value(20, 200), depth), angle)
                cases.add("FOURSADDLE", method, (value(20, 200), value(1, 20), depth), angle)
            # rolling: true depth exactly at, just under and just over the limit
            rise, roll = limit * F(3, 5), limit * F(4, 5)
            for delta in (0, -step, step):
                cases.add("ROLLING", method, (value(20, 200), rise + delta, roll), angle)
            # not a perfect square, either side of the limit
            rise = F(rng.randint(500, int(limit) * 900), 1000)
            leg = math.isqrt(math.floor((limit ** 2 - rise ** 2) * 10 ** 6))
            for n in (leg, leg + 1):
                cases.add("ROLLING", method, (value(20, 200), rise, F(n, 1000)), angle)
        for depth in (F(1, 2), F(2), F(6)):
            cases.add("OFFSET", method, (value(20, 200), depth), "10")
            cases.add("FOURSADDLE", method, (value(20, 200), F(6), depth), "10")
        for angle in ("45", "60"):  # saddles never warn
            cases.add("SADDLE", method, (value(20, 200), F(1)), angle)
        for angle in ANGLES:  # kicks never warn
            cases.add("KICK", method, (F(1),), angle)


def add_depth_halves(cases):
    """True depth exactly halfway between two 1/10000 steps."""
    for method in ("EXACT", "FIELD"):
        for angle in ANGLES:
            k = 2 * rng.randint(50, 800) + 1
            cases.add("ROLLING", method, (value(100, 200), F(3 * k, 800), F(4 * k, 800)), angle)


def add_limits(cases):
    """Below, exactly at and above each warning limit, where an input can express it."""
    fine, step = F(1, DENOMINATOR), F(1, 1000)
    deltas = (-step, -fine, F(0), fine, step)
    for method in ("EXACT", "FIELD"):
        # 5 inch bend spacing
        for angle in ANGLES:
            mult = (EXACT_OFFSET if method == "EXACT" else FIELD_OFFSET)[angle][0]
            edge = 5 / mult
            low = F(math.floor(edge * 1000), 1000)
            depths = [low, low + step] if low != edge else [edge - step, edge, edge + step]
            for depth in depths:
                cases.add("OFFSET", method, (value(30, 90), depth), angle)
                cases.add("FOURSADDLE", method, (value(30, 90), value(6, 20), depth), angle)
                rise = depth * F(3, 5)
                if allowed(rise) and allowed(depth * F(4, 5)):
                    cases.add("ROLLING", method, (value(30, 90), rise, depth * F(4, 5)), angle)
                else:
                    rise = F(math.floor(depth * 600), 1000)
                    roll = F(round(math.sqrt(depth ** 2 - rise ** 2) * 1000), 1000)
                    cases.add("ROLLING", method, (value(30, 90), rise, roll), angle)
        # 5 inch width and 1 inch saddle height
        for delta in deltas:
            cases.add("FOURSADDLE", method, (value(30, 90), 5 + delta, F(8)), rng.choice(ANGLES))
            for angle in ("45", "60"):
                cases.add("SADDLE", method, (value(30, 90), 1 + delta), angle)
        # 2 inches from the end and 120 inches long, for distance-based kinds
        for kind, rest, angles in (("OFFSET", (F(5),), ANGLES),
                                   ("ROLLING", (F(3), F(4)), ANGLES),
                                   ("FOURSADDLE", (F(6), F(5)), ANGLES),
                                   ("SADDLE", (F(5),), ("45", "60"))):
            for angle in rng.sample(angles, 2):
                zero = raw_marks(kind, method, (F(0),) + rest, angle)
                for limit, anchor in ((2, min(zero)), (120, max(zero))):
                    for delta in (-step, F(0), step):
                        a = limit - anchor + delta
                        if not allowed(a):
                            a = F(math.floor(a * 1000) if delta <= 0 else math.ceil(a * 1000), 1000)
                        if a > 0:
                            cases.add(kind, method, (a,) + rest, angle)
        # kicks past 120 inches
        for angle in ANGLES:
            mult = raw_marks("KICK", method, (F(1),), angle)[0]
            edge = 120 / mult
            low = F(math.floor(edge * 1000), 1000)
            for depth in ([low, low + step] if low != edge else [edge - step, edge, edge + step]):
                cases.add("KICK", method, (depth,), angle)
    for delta in deltas:
        takeup = rng.choice([F(5), F(6), F(8), F(11)])
        cases.add("STUB", "-", (takeup + 2 + delta, takeup))
        cases.add("STUB", "-", (takeup + 120 + delta, takeup))
        cases.add("BACK", "-", (120 + delta,))
        cases.add("TIGHT", "-", (takeup + 120 + delta, takeup))
        cases.add("TIGHT", "-", (takeup + 2 + delta, takeup))  # never END


def random_case(cases, kind, method, angle, want_error):
    for _ in range(2000):
        if kind == "BACK":
            args = (value(241, 400) if want_error else value(1, 240),)
        elif kind in ("STUB", "TIGHT"):
            height = value(1, 12) if want_error else value(5, 240)
            args = (height, rng.choice([F(5), F(6), F(8), F(11), value(1, 14)]))
        elif kind == "KICK":
            args = (value(241, 400) if want_error else value(F(1, 4), 40),)
        else:
            distance = value(1, 30) if want_error else value(10, 236)
            if want_error:
                rest = depth_args(kind, F(8), F(60))
            else:
                low, high = rng.choice([(F(1, 4), F(8)), (F(2), F(12)), (F(8), F(36))])
                rest = depth_args(kind, low, high)
            args = (distance,) + rest
        if (solve(kind, method, args, angle) == "ERROR") == want_error:
            if cases.add(kind, method, args, angle):
                return
    raise RuntimeError(f"no case for {kind} {method} {angle} {want_error}")


QUOTAS = {"STUB": 120, "BACK": 60, "TIGHT": 80, "OFFSET": 320, "SADDLE": 200,
          "ROLLING": 280, "KICK": 100, "FOURSADDLE": 240}
ERROR_SHARE = 0.08


def generate():
    cases = Cases()
    add_boundaries(cases)
    add_warnings(cases)
    add_coinciding(cases)
    add_depth_halves(cases)
    add_limits(cases)
    for kind, method, angle in variants():
        add_halves(cases, kind, method, angle, 6 if kind in KINDS_NO_METHOD else 2)
        if kind != "KICK" or angle in ("10", "45"):
            add_tiny(cases, kind, method, angle)

    for kind, quota in QUOTAS.items():
        options = [v for v in variants() if v[0] == kind]
        errors = round(quota * ERROR_SHARE)
        i = 0
        while cases.count(kind) < quota:
            short = errors - cases.count(kind, True)
            want_error = short > 0 and (rng.random() < 0.3 or quota - cases.count(kind) <= short)
            _, method, angle = options[i % len(options)]
            random_case(cases, kind, method, angle, want_error)
            i += 1
        assert cases.count(kind) == quota, (kind, cases.count(kind))
    return list(cases.lines.values())


def summarize(cases_lines):
    rows = [line.split("|") for line in cases_lines]
    errors = [r for r in rows if r[3] == "ERROR"]
    print(f"total: {len(rows)}")
    print("by kind:", dict(Counter(r[0] for r in rows)))
    print("ERROR:", len(errors), f"({len(errors) / len(rows):.1%})", dict(Counter(r[0] for r in errors)))
    split = [r[3].split(";")[1:] for r in rows]
    print("codes:", {c: sum(c in codes for codes in split) for c in CODES},
          "any:", sum(map(bool, split)))
    print("combos:", dict(Counter(";".join(c) for c in split if c)))
    half = coincide = square = other = 0
    for kind, method, inputs, result in rows:
        parts = inputs.split(";")
        n = len(FIELDS[kind])
        args = tuple(F(x) for x in parts[:n])
        angle = parts[n] if len(parts) > n else "-"
        if kind == "ROLLING":
            s = args[1] ** 2 + args[2] ** 2
            is_square = all(math.isqrt(v) ** 2 == v for v in (s.numerator, s.denominator))
            square += is_square
            other += not is_square
        if all(0 < x <= LIMIT for x in args):
            raw = raw_marks(kind, method, args, angle)
            rounded = [round_sixteenths(m) for m in raw]
            coincide += min(rounded) > 0 and len(set(rounded)) != len(rounded)
            half += result != "ERROR" and any((m * 16).denominator == 2 for m in raw)
    print(f"exact halves: {half}, coinciding: {coincide}, rolling square/non-square: {square}/{other}")


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    self_test()
    lines = generate()
    out = Path(sys.argv[1])
    out.parent.mkdir(parents=True, exist_ok=True)
    with open(out, "w", encoding="utf-8", newline="\n") as handle:
        handle.write("\n".join(lines) + "\n")
    summarize(lines)


if __name__ == "__main__":
    main()
