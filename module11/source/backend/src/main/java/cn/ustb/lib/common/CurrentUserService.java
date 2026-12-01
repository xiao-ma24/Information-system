package cn.ustb.lib.common;

public interface CurrentUserService {

	/** Returns the logged-in user or null. DBA swaps the implementation at integration time. */
	CurrentUser current();
}
