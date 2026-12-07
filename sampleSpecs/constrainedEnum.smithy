$version: "2"

namespace smithy4s.example

use alloy#openEnum

@length(min: 2)
@pattern("^[A-Z]+$")
enum ShapeConstrainedLetters {
    AA
    BB
}

@range(min: 2, max: 10)
intEnum ShapeConstrainedCard {
    TWO = 2
    THREE = 3
}

@openEnum
@length(min: 2)
enum OpenShapeConstrainedLetters {
    AA
}

@openEnum
@range(min: 2)
intEnum OpenShapeConstrainedCard {
    TWO = 2
}

// see https://github.com/disneystreaming/smithy4s/issues/1282
// We're testing that the render code compiles correctly, which
// depends on the presence of a RefinementProvider between Range
// and an enumeration value.
structure StructureConstrainingEnum {
    @length(min: 2)
    @pattern("$aaa$")
    letter: Letters

    @range(max: 1)
    card: FaceCard
}
