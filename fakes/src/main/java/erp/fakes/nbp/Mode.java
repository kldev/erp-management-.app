package erp.fakes.nbp;

import com.fasterxml.jackson.annotation.JsonProperty;

/** How the fake bank behaves until somebody changes it or the program starts again. */
enum Mode {
    @JsonProperty("ok")
    OK,
    /** A correct answer after a few seconds. */
    @JsonProperty("slow")
    SLOW,
    @JsonProperty("error")
    ERROR,
    /** Keeps the connection open and says nothing. */
    @JsonProperty("no_answer")
    NO_ANSWER,
    @JsonProperty("no_data")
    NO_DATA
}
