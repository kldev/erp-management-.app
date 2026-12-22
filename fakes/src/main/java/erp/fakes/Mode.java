package erp.fakes;

import com.fasterxml.jackson.annotation.JsonProperty;

/** How a fake service behaves until somebody changes it or the program starts again. */
public enum Mode {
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
