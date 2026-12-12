"""Minimal deterministic Minecraft 26.3 Structure NBT reader and writer (stdlib only)."""

from __future__ import annotations

import gzip
import io
import struct
from dataclasses import dataclass
from typing import Any

DATA_VERSION = 5023

TAG_END = 0
TAG_BYTE = 1
TAG_SHORT = 2
TAG_INT = 3
TAG_LONG = 4
TAG_FLOAT = 5
TAG_DOUBLE = 6
TAG_BYTE_ARRAY = 7
TAG_STRING = 8
TAG_LIST = 9
TAG_COMPOUND = 10
TAG_INT_ARRAY = 11
TAG_LONG_ARRAY = 12


@dataclass(frozen=True)
class Byte:
    value: int


@dataclass(frozen=True)
class Short:
    value: int


@dataclass(frozen=True)
class Int:
    value: int


@dataclass(frozen=True)
class Long:
    value: int


@dataclass(frozen=True)
class Float:
    value: float


@dataclass(frozen=True)
class Double:
    value: float


@dataclass(frozen=True)
class IntArray:
    values: tuple[int, ...]


@dataclass(frozen=True)
class ListTag:
    elem_type: int
    items: tuple[Any, ...]


def _write_str(buf: io.BytesIO, text: str) -> None:
    raw = text.encode("utf-8")
    buf.write(struct.pack(">H", len(raw)))
    buf.write(raw)


def _tag_type(value: Any) -> int:
    if isinstance(value, Byte):
        return TAG_BYTE
    if isinstance(value, Short):
        return TAG_SHORT
    if isinstance(value, Int):
        return TAG_INT
    if isinstance(value, Long):
        return TAG_LONG
    if isinstance(value, Float):
        return TAG_FLOAT
    if isinstance(value, Double):
        return TAG_DOUBLE
    if isinstance(value, IntArray):
        return TAG_INT_ARRAY
    if isinstance(value, ListTag):
        return TAG_LIST
    if isinstance(value, bool):
        return TAG_BYTE
    if isinstance(value, int):
        return TAG_INT
    if isinstance(value, float):
        return TAG_DOUBLE
    if isinstance(value, str):
        return TAG_STRING
    if isinstance(value, dict):
        return TAG_COMPOUND
    if isinstance(value, (list, tuple)):
        return TAG_LIST
    raise TypeError(f"Unsupported NBT value type: {type(value)!r}")


def _write_payload(buf: io.BytesIO, tid: int, value: Any) -> None:
    if tid == TAG_BYTE:
        v = value.value if isinstance(value, Byte) else int(value)
        buf.write(struct.pack(">b", v))
    elif tid == TAG_SHORT:
        v = value.value if isinstance(value, Short) else int(value)
        buf.write(struct.pack(">h", v))
    elif tid == TAG_INT:
        v = value.value if isinstance(value, Int) else int(value)
        buf.write(struct.pack(">i", v))
    elif tid == TAG_LONG:
        v = value.value if isinstance(value, Long) else int(value)
        buf.write(struct.pack(">q", v))
    elif tid == TAG_FLOAT:
        v = value.value if isinstance(value, Float) else float(value)
        buf.write(struct.pack(">f", v))
    elif tid == TAG_DOUBLE:
        v = value.value if isinstance(value, Double) else float(value)
        buf.write(struct.pack(">d", v))
    elif tid == TAG_STRING:
        _write_str(buf, value)
    elif tid == TAG_INT_ARRAY:
        vals = value.values
        buf.write(struct.pack(">i", len(vals)))
        for item in vals:
            buf.write(struct.pack(">i", item))
    elif tid == TAG_LIST:
        if isinstance(value, ListTag):
            elem_type = value.elem_type
            items = value.items
        else:
            items = tuple(value)
            elem_type = TAG_END if not items else _tag_type(items[0])
        buf.write(struct.pack(">bi", elem_type, len(items)))
        for item in items:
            _write_payload(buf, elem_type, item)
    elif tid == TAG_COMPOUND:
        for key, item in value.items():
            child_tid = _tag_type(item)
            buf.write(struct.pack(">b", child_tid))
            _write_str(buf, key)
            _write_payload(buf, child_tid, item)
        buf.write(struct.pack(">b", TAG_END))
    else:
        raise ValueError(f"Unsupported NBT tag id: {tid}")


def encode_nbt_gzip(root: dict[str, Any]) -> bytes:
    """Encode a root compound tag as deterministic gzip-compressed NBT bytes."""
    raw = io.BytesIO()
    raw.write(struct.pack(">b", TAG_COMPOUND))
    _write_str(raw, "")
    _write_payload(raw, TAG_COMPOUND, root)
    out = io.BytesIO()
    with gzip.GzipFile(filename="", mode="wb", fileobj=out, mtime=0) as gz:
        gz.write(raw.getvalue())
    return out.getvalue()


def decode_nbt_gzip(data: bytes) -> dict[str, Any]:
    """Decode a gzip-compressed NBT file into plain Python structures."""
    raw = gzip.decompress(data)
    buf = io.BytesIO(raw)

    def read_fmt(fmt: str) -> tuple[Any, ...]:
        size = struct.calcsize(fmt)
        chunk = buf.read(size)
        if len(chunk) != size:
            raise EOFError("Truncated NBT stream")
        return struct.unpack(fmt, chunk)

    def read_str() -> str:
        length = read_fmt(">H")[0]
        return buf.read(length).decode("utf-8")

    def read_tag(tid: int) -> Any:
        if tid == TAG_BYTE:
            return read_fmt(">b")[0]
        if tid == TAG_SHORT:
            return read_fmt(">h")[0]
        if tid == TAG_INT:
            return read_fmt(">i")[0]
        if tid == TAG_LONG:
            return read_fmt(">q")[0]
        if tid == TAG_FLOAT:
            return read_fmt(">f")[0]
        if tid == TAG_DOUBLE:
            return read_fmt(">d")[0]
        if tid == TAG_BYTE_ARRAY:
            n = read_fmt(">i")[0]
            return list(buf.read(n))
        if tid == TAG_STRING:
            return read_str()
        if tid == TAG_LIST:
            elem_type, n = read_fmt(">bi")
            return [read_tag(elem_type) for _ in range(n)]
        if tid == TAG_COMPOUND:
            out: dict[str, Any] = {}
            while True:
                child_tid = read_fmt(">b")[0]
                if child_tid == TAG_END:
                    break
                key = read_str()
                out[key] = read_tag(child_tid)
            return out
        if tid == TAG_INT_ARRAY:
            n = read_fmt(">i")[0]
            return [read_fmt(">i")[0] for _ in range(n)]
        if tid == TAG_LONG_ARRAY:
            n = read_fmt(">i")[0]
            return [read_fmt(">q")[0] for _ in range(n)]
        raise ValueError(f"Unknown NBT tag id: {tid}")

    root_tid = read_fmt(">b")[0]
    if root_tid != TAG_COMPOUND:
        raise ValueError(f"Expected root TAG_Compound, got {root_tid}")
    _ = read_str()
    return read_tag(TAG_COMPOUND)
