const int minKeyboardHeightDp = 240;
const int maxKeyboardHeightDp = 420;
const int defaultKeyboardHeightDp = 330;
const int keyboardHeightStepDp = 10;

int snapKeyboardHeightDp(int rawDp) {
  final clamped = rawDp.clamp(minKeyboardHeightDp, maxKeyboardHeightDp);
  final offset = clamped - minKeyboardHeightDp;
  final steps = (offset + keyboardHeightStepDp ~/ 2) ~/ keyboardHeightStepDp;
  return (minKeyboardHeightDp + steps * keyboardHeightStepDp).clamp(
    minKeyboardHeightDp,
    maxKeyboardHeightDp,
  );
}
