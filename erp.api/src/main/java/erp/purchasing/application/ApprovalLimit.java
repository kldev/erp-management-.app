package erp.purchasing.application;

import erp.shared.domain.Money;

/** Port. The net total from which the author of a purchase may not approve it. */
public interface ApprovalLimit {

    Money forAuthor();
}
