#!/usr/bin/env python3
"""Encode a fixture's recorded frames as an H.264 MP4 without ffmpeg on the PATH.

For a machine where `ffmpeg` is not installed. It needs the PyAV and Pillow packages (`av`, `PIL`); PyAV carries its
own encoder. The result matches what the ffmpeg line in docs/reference/testing.md produces: yuv420p, nearest-neighbour
scaling, the moov atom first.

    py -3 tools/encode_recording.py <frames dir> <output.mp4> --pattern frame-%04d.png --size 1920x1080

The script fails when a frame in the range is missing, and decodes the finished file to check it.
"""
import argparse
import os
import sys

import av
from PIL import Image


def main():
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("frames", help="directory holding the frame files")
    parser.add_argument("output", help="the MP4 to write")
    parser.add_argument("--pattern", default="frame-%04d.png", help="frame file name, printf style")
    parser.add_argument("--start", type=int, default=0, help="number of the first frame")
    parser.add_argument("--count", type=int, help="frames to encode; every frame from --start when left out")
    parser.add_argument("--rate", type=int, default=20, help="frames a second: 20 for a frame every tick")
    parser.add_argument("--size", default="1280x720", help="output size, as WIDTHxHEIGHT")
    parser.add_argument("--crf", default="19")
    args = parser.parse_args()

    width, height = (int(part) for part in args.size.lower().split("x"))
    count = args.count
    if count is None:
        count = 0
        while os.path.exists(os.path.join(args.frames, args.pattern % (args.start + count))):
            count += 1
    paths = [os.path.join(args.frames, args.pattern % (args.start + index)) for index in range(count)]
    missing = [path for path in paths if not os.path.exists(path)]
    if not paths or missing:
        sys.exit("No frames to encode." if not paths else f"{len(missing)} frames are missing, the first {missing[0]}")

    os.makedirs(os.path.dirname(os.path.abspath(args.output)), exist_ok=True)
    with av.open(args.output, "w", options={"movflags": "+faststart"}) as container:
        stream = container.add_stream("libx264", rate=args.rate)
        stream.width, stream.height, stream.pix_fmt = width, height, "yuv420p"
        stream.options = {"crf": args.crf, "preset": "fast"}
        for path in paths:
            with Image.open(path) as image:
                frame = av.VideoFrame.from_image(image.convert("RGB").resize((width, height), Image.NEAREST))
            container.mux(stream.encode(frame))
        container.mux(stream.encode())

    with av.open(args.output) as container:
        video = container.streams.video[0]
        decoded = sum(1 for _ in container.decode(video))
        if decoded != count:
            sys.exit(f"Encoded {count} frames but decoded {decoded} from {args.output}")
        print(f"{args.output}: {video.codec_context.name} {video.width}x{video.height}, {decoded} frames at "
              f"{video.average_rate} fps, {decoded / args.rate:.1f} s, {os.path.getsize(args.output)} bytes")


if __name__ == "__main__":
    main()
