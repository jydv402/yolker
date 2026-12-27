sealed class Result<T, F> {
  const new();
}

final class Ok<T, F> extends Result<T, F> {
  const new(this.value);
  final T value;
}

final class Err<T, F> extends Result<T, F> {
  const new(this.failure);
  final F failure;
}
