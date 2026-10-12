package energy.lux.uiservices.inputs;

/// A page a project adds to the standard pages of the main interface.
///
/// The page comes right after the standard page named by `after`, under the same tab. A control is put on the
/// page by giving it the id of the page as its group. The page is not shown while it holds no controls, or
/// while an energy hub is open.
public record InputPage(String id, String label, String after) {}
