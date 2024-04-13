package aeonics.template;

import java.util.Arrays;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import aeonics.data.Data;
import aeonics.entity.Entity;
import aeonics.manager.Config;
import aeonics.manager.Manager;
import aeonics.manager.Translator;
import aeonics.manager.Vault;
import aeonics.util.Documented;
import aeonics.util.Internal;
import aeonics.util.StringUtils;

/**
 * This class represents an initialization parameter for an {@link Entity}. 
 * It is used by the corresponding {@link Template} to create and populate new instances of the entity.
 */
@SuppressWarnings("unchecked")
public class Parameter implements Documented
{
	/**
	 * Creates a new parameter
	 * @param name the parameter name (should be or will be converted to lower case)
	 * @throws IllegalArgumentException if the name is null or blank.
	 */
	public Parameter(String name)
	{
		if( name == null || name.isBlank() ) throw new IllegalArgumentException("Parameter name is mandatory");
		this.name = StringUtils.toLowerCase(name);
	}
	
	/**
	 * The parameter name
	 */
	private String name;
	/**
	 * Returns the parameter name
	 * @return the parameter name
	 */
	public String name() { return name; }
	
	/**
	 * The parameter summary
	 */
	private String summary = "";
	/**
	 * Returns the parameter summary
	 * @return the parameter summary
	 */
	public String summary() { return summary; }
	/**
	 * Sets the parameter summary
	 * @param <P> this parameter type
	 * @param value the summary
	 * @return this
	 */
	public <P extends Parameter> P summary(String value) { summary = value; return (P)this; }
	
	/**
	 * The parameter description
	 */
	private String description = "";
	/**
	 * Returns the parameter description
	 * @return the parameter description
	 */
	public String description() { return description; }
	/**
	 * Sets the parameter description
	 * @param <P> this parameter type
	 * @param value the description
	 * @return this
	 */
	public <P extends Parameter> P description(String value) { description = value; return (P)this; }
	
	/**
	 * Whether or not this parameter is bindable
	 */
	private boolean bindable = true;
	/**
	 * Returns whether or not this parameter is bindable.
	 * @return whether or not this parameter is bindable
	 * @see #bindable(boolean)
	 */
	public boolean bindable() { return bindable; }
	/**
	 * Sets whether or not this parameter is bindable.
	 * Bindable parameters may contain <code>${...}</code> constructs that will be substituted at runtime
	 * depending on the context, or the configuration.
	 * @param <P> this parameter type
	 * @param value whether or not to perform binding at runtime
	 * @return this
	 */
	public <P extends Parameter> P bindable(boolean value) { bindable = value; return (P)this; }
	
	/**
	 * Validates the provided value against the restrictions of this parameter
	 * @param value the value to validate
	 * @return true if the value is valid for this parameter, false otherwise
	 */
	public boolean validate(Data value)
	{
		// TODO : add conditions to validate the value
		return true;
	}
	
	/**
	 * The default value
	 */
	private Data defaultValue = Data.empty();
	/**
	 * Returns the default value of this parameter
	 * @return the default value of this parameter
	 */
	public Data defaultValue() { return defaultValue; }
	/**
	 * Defines an optional default value for this parameter.
	 * @param <P> this parameter type
	 * @param value the default value
	 * @return this
	 */
	public <P extends Parameter> P defaultValue(Data value) { defaultValue = value; return (P)this; }
	
	/**
	 * The binding pattern
	 */
	private static Pattern bindingPattern = Pattern.compile("\\$\\{([a-z]+):(.+?)\\}");
	
	/**
	 * Computes the final value of this parameter considering the binding context if applicable.
	 * @param value the parameter value
	 * @param context the current context
	 * @return the final parameter value
	 * @hidden
	 */
	@Internal
	public Data resolve(Data value, Data context)
	{
		if( value == null || value.isEmpty() ) value = defaultValue();
		if( value == null || value.isEmpty() || !bindable() || !value.isString() ) return value;
		
		StringBuilder sb = new StringBuilder();
		Matcher matcher = bindingPattern.matcher(value.asString());
		while( matcher.find() )
		{
			String name = matcher.group(2);
			switch(matcher.group(1))
			{
				case "config":
					try { matcher.appendReplacement(sb, Objects.requireNonNullElse(Manager.of(Config.class).get(name).asString(), "")); }
					catch(Exception e) { matcher.appendReplacement(sb, ""); }
					break;
				case "context":
					try { matcher.appendReplacement(sb, context != null ? context.getNested(name).asString() : ""); }
					catch(Exception e) { matcher.appendReplacement(sb, ""); }
					break;
				case "secret":
					try { matcher.appendReplacement(sb, Objects.requireNonNullElse(Manager.of(Vault.class).get(name).toString(), "")); }
					catch(Exception e) { matcher.appendReplacement(sb, ""); }
					break;
				case "translate":
					try
					{
						String[] parts = StringUtils.split(name, "|");
						if( parts.length == 0 ) { matcher.appendReplacement(sb, ""); break; }
						String language = Manager.of(Translator.class).language();
						int i = 0;
						if( parts.length > 1 && parts[0].length() == 2 ) { language = parts[0]; i = 1; }
						String text = StringUtils.substitute(Manager.of(Translator.class).get(parts[i], language), "{}", Arrays.copyOfRange(parts, i, parts.length));
						matcher.appendReplacement(sb, text);
					}
					catch(Exception e) { matcher.appendReplacement(sb, ""); }
					break;
				default:
					matcher.appendReplacement(sb, "");
					break;
			}
		}
		matcher.appendTail(sb);
		
		return Data.of(sb.toString());
	}
	
	public Data export()
	{
		return Documented.super.export()
			.put("bindable", bindable())
			.put("defaultValue", defaultValue());
	}
}
