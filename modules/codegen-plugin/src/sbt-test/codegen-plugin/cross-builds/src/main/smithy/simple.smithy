$version: "2"

namespace smithy4s.example

use alloy#preserveKeyOrder

structure Simple {}

@preserveKeyOrder
map Ordered {
    key: String
    value: String
}
