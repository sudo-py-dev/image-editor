"""Turns Google's selfie_segmenter.tflite into app/src/main/assets/person.bin, which PersonFinder.kt reads.

pip install tflite numpy
python scripts/convert_model.py selfie_segmenter.tflite app/src/main/assets/person.bin

Model: https://storage.googleapis.com/mediapipe-models/image_segmenter/selfie_segmenter/float16/latest/selfie_segmenter.tflite
License: Apache 2.0
"""

import struct
import sys

import numpy as np
import tflite

OPS = {
    "CONV_2D": 0,
    "DEPTHWISE_CONV_2D": 1,
    "CUSTOM": 2,  # transposed convolution, 2x2 with step 2
    "ADD": 3,
    "MUL": 4,
    "AVERAGE_POOL_2D": 5,  # always over the whole picture
    "RESIZE_BILINEAR": 6,  # always to twice the size
    "RELU": 7,
    "HARD_SWISH": 8,
    "LOGISTIC": 9,
}


def main(source, target):
    model = tflite.Model.GetRootAsModel(open(source, "rb").read(), 0)
    graph = model.Subgraphs(0)
    names = {v: k for k, v in vars(tflite.BuiltinOperator).items() if isinstance(v, int)}
    half = {}
    steps = []
    for index in range(graph.OperatorsLength()):
        op = graph.Operators(index)
        code = model.OperatorCodes(op.OpcodeIndex())
        name = names[max(code.BuiltinCode(), code.DeprecatedBuiltinCode())]
        inputs = [int(i) for i in op.InputsAsNumpy()]
        output = int(op.OutputsAsNumpy()[0])
        if name == "DEQUANTIZE":
            half[output] = inputs[0]
            continue
        steps.append((name, op, inputs, output))

    def weights(tensor):
        data = model.Buffers(graph.Tensors(half[tensor]).Buffer()).DataAsNumpy()
        return np.frombuffer(data.tobytes(), "<f2").astype(">f2").tobytes()

    with open(target, "wb") as out:
        out.write(struct.pack(">hhh", len(steps), int(graph.InputsAsNumpy()[0]), int(graph.OutputsAsNumpy()[0])))
        for name, op, inputs, output in steps:
            second = inputs[1] if name in ("ADD", "MUL") else -1
            out.write(struct.pack(">bhhh", OPS[name], inputs[0], second, output))
            if OPS[name] > 2:
                continue
            kernel = [int(n) for n in graph.Tensors(inputs[1]).ShapeAsNumpy()]
            stride = 2
            if name != "CUSTOM":
                options = {"CONV_2D": tflite.Conv2DOptions, "DEPTHWISE_CONV_2D": tflite.DepthwiseConv2DOptions}[name]()
                raw = op.BuiltinOptions()
                options.Init(raw.Bytes, raw.Pos)
                stride = options.StrideH()
            channels = kernel[3] if name == "DEPTHWISE_CONV_2D" else kernel[0]
            out.write(struct.pack(">bbh", stride, kernel[1], channels))
            for tensor in inputs[1:3]:
                data = weights(tensor)
                out.write(struct.pack(">i", len(data) // 2))
                out.write(data)


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
